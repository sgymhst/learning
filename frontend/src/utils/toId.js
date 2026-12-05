// dataset の値を整数 ID に変換する。未定義・空文字・数値でない場合は null を返す
// （Number(undefined) は NaN になり、そのまま API に送られてしまうため）
export const toId = (value) => {
  if (value == null || value === '') return null
  const n = Number(value)
  return Number.isInteger(n) ? n : null
}

export const unusedForCiCheck = () => {
  const neverUsed = 1
}
