# SSH into the EC2 server through SSM Session Manager (port 22 stays closed).
# Usage:  .\infra\connect.ps1                  (interactive shell)
#         .\infra\connect.ps1 "java -version"  (run one command)
# Needs: AWS CLI, Session Manager plugin, Windows OpenSSH client, terraform apply done.
param(
    [string]$Command = "",
    [string]$AwsProfile = "schedule-app-key",
    [string]$Region = "ap-southeast-2"
)
$ErrorActionPreference = "Stop"

$plugin = "C:\Program Files\Amazon\SessionManagerPlugin\bin"
if ($env:Path -notlike "*$plugin*") { $env:Path += ";$plugin" }
$env:AWS_PROFILE = $AwsProfile
$env:AWS_REGION = $Region

# The instance ID changes on every rebuild, so read it from Terraform.
$id = terraform "-chdir=$PSScriptRoot\app" output -raw instance_id
if ($LASTEXITCODE -ne 0 -or $id -notlike "i-*") { throw "instance_id not found. Run terraform apply first." }

$key = Join-Path $HOME ".ssh\schedule-app"
if (-not (Test-Path $key)) {
    New-Item -ItemType Directory -Force (Split-Path $key) | Out-Null
    # '""' is how Windows PowerShell 5.1 passes an empty passphrase to a native command
    ssh-keygen -q -t ed25519 -f $key -N '""'
    if ($LASTEXITCODE -ne 0) { throw "ssh-keygen failed" }
}

# The public key is accepted by the server for 60 seconds only.
aws ec2-instance-connect send-ssh-public-key --instance-id $id --instance-os-user ec2-user --ssh-public-key "file://$key.pub" --query Success --output text | Out-Null
if ($LASTEXITCODE -ne 0) { throw "could not send the public key" }

$proxy = "ProxyCommand=aws ssm start-session --target %h --document-name AWS-StartSSHSession --parameters portNumber=%p"
$sshArgs = @("-i", $key, "-o", $proxy, "-o", "StrictHostKeyChecking=accept-new", "ec2-user@$id")
if ($Command) { $sshArgs += $Command }
ssh @sshArgs
exit $LASTEXITCODE
