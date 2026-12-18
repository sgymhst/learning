# Build the app and deploy it to the EC2 server created by infra/app.
# Usage:  .\scripts\deploy.ps1                    (frontend and backend)
#         .\scripts\deploy.ps1 -Target frontend   (screen files only, no restart)
#         .\scripts\deploy.ps1 -Target backend    (jar only, restarts the app)
# Needs: AWS CLI, Terraform, Java 21, Node.js, and "terraform apply" done in infra/app.
# This file is ASCII only: Windows PowerShell 5.1 misreads UTF-8 without BOM.
param(
    [ValidateSet("all", "frontend", "backend")]
    [string]$Target = "all",
    [string]$AwsProfile = "schedule-app-key",
    [string]$Region = "ap-southeast-2"
)
$ErrorActionPreference = "Stop"
$env:AWS_PROFILE = $AwsProfile
$env:AWS_REGION = $Region
$env:AWS_PAGER = ""

$root = Split-Path $PSScriptRoot -Parent
$front = $Target -ne "backend"
$back = $Target -ne "frontend"

function Assert-Ok([string]$What) {
    if ($LASTEXITCODE -ne 0) { throw "$What failed (exit code $LASTEXITCODE)" }
}

function Get-TfOutput([string]$Name) {
    $value = terraform "-chdir=$root\infra\app" output -raw $Name
    if ($LASTEXITCODE -ne 0 -or -not $value) { throw "terraform output '$Name' not found. Run terraform apply first." }
    return $value
}

# Read the destination first, so that nothing is built when there is no server
$bucket = Get-TfOutput "artifacts_bucket"
$instance = Get-TfOutput "instance_id"
$url = Get-TfOutput "site_url"

# --- Build everything before uploading anything
if ($back) {
    Push-Location "$root\backend"
    try {
        .\mvnw.cmd -B -q clean package
        Assert-Ok "backend build (includes tests)"
    } finally { Pop-Location }
    $jars = @(Get-ChildItem "$root\backend\target\backend-*.jar")
    if ($jars.Count -ne 1) { throw "expected exactly one jar in backend\target, found $($jars.Count)" }
}
if ($front) {
    Push-Location "$root\frontend"
    try {
        npm ci
        Assert-Ok "npm ci"
        npm run build
        Assert-Ok "frontend build"
    } finally { Pop-Location }
}

# --- Upload
if ($back) {
    aws s3 cp $jars[0].FullName "s3://$bucket/app.jar" --only-show-errors
    Assert-Ok "upload of the jar"
}
if ($front) {
    aws s3 sync "$root\frontend\dist" "s3://$bucket/web" --delete --only-show-errors
    Assert-Ok "upload of the screen files"
}

# --- Commands that run on the server (as root, through SSM)
$commands = @(
    "set -eu",
    # right after "terraform apply" the first boot script may still be running
    "cloud-init status --wait >/dev/null || { echo 'first boot script failed, see /var/log/user-data.log'; exit 1; }"
)
if ($front) {
    # download next to the live folder and swap, so a failed download keeps the old screen
    $commands += @(
        "cd /opt/schedule-app",
        "rm -rf web.new web.old",
        "aws s3 sync s3://$bucket/web web.new --region $Region --only-show-errors",
        "test -f web.new/index.html",
        "chown -R app:app web.new",
        "chmod -R a+rX web.new",
        "mv web web.old",
        "mv web.new web",
        "rm -rf web.old",
        "echo 'screen files updated'"
    )
}
if ($back) {
    $commands += @(
        "aws s3 cp s3://$bucket/app.jar /opt/schedule-app/app.jar.new --region $Region --only-show-errors",
        "chown app:app /opt/schedule-app/app.jar.new",
        "mv /opt/schedule-app/app.jar.new /opt/schedule-app/app.jar",
        "systemctl restart schedule-app",
        "code=000; for i in `$(seq 1 60); do code=`$(curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1:8080/api/lists || true); [ `"`$code`" = 200 ] && break; sleep 5; done",
        "[ `"`$code`" = 200 ] || { echo `"app did not answer (last code `$code)`"; journalctl -u schedule-app -n 60 --no-pager; exit 1; }",
        "echo 'app restarted and answering'"
    )
}

# The commands go through a file: PowerShell 5.1 breaks quotes in native command arguments
$paramFile = Join-Path ([IO.Path]::GetTempPath()) "schedule-app-deploy.json"
$json = @{ commands = $commands; executionTimeout = @("900") } | ConvertTo-Json
[IO.File]::WriteAllText($paramFile, $json, (New-Object Text.UTF8Encoding($false)))

try {
    # right after "terraform apply" the server may not be registered in SSM yet, so retry
    $commandId = $null
    for ($i = 1; $i -le 30 -and -not $commandId; $i++) {
        $ErrorActionPreference = "Continue"
        $commandId = aws ssm send-command --instance-ids $instance --document-name AWS-RunShellScript `
            --parameters "file://$paramFile" --query Command.CommandId --output text
        $sent = $LASTEXITCODE
        $ErrorActionPreference = "Stop"
        if ($sent -ne 0) { $commandId = $null; Start-Sleep -Seconds 10 }
    }
    if (-not $commandId) { throw "could not send the command to the server (see the errors above)" }
} finally {
    Remove-Item $paramFile -ErrorAction SilentlyContinue
}

Write-Host "waiting for the server ($commandId) ..."
do {
    Start-Sleep -Seconds 5
    $ErrorActionPreference = "Continue"
    # fails for a moment right after sending, while the invocation is not visible yet
    $result = aws ssm get-command-invocation --command-id $commandId --instance-id $instance --output json 2>$null
    $ErrorActionPreference = "Stop"
    $invocation = if ($result) { $result | Out-String | ConvertFrom-Json } else { $null }
    $waiting = -not $invocation -or @("Pending", "InProgress", "Delayed") -contains $invocation.Status
    $tries++
} while ($waiting -and $tries -lt 200)

if ($invocation) {
    Write-Host $invocation.StandardOutputContent
    if ($invocation.StandardErrorContent) { Write-Host $invocation.StandardErrorContent }
}
if (-not $invocation -or $invocation.Status -ne "Success") {
    throw "deploy on the server failed (status: $($invocation.Status))"
}

# Reachable from this PC, and closed without the password (-k: self-signed certificate)
$code = curl.exe -k -s -m 20 -o NUL -w "%{http_code}" "$url/"
if ($code -ne "401") {
    throw "deployed, but $url did not answer 401 from this PC (got $code). Check allowed_cidr (infra/README.md chapter 9)."
}
Write-Host "done: $url"
