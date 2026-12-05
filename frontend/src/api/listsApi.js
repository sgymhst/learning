const BASE = '/api'

const json = (res) => {
  if (!res.ok) throw new Error(`HTTP ${res.status}`)
  return res.json()
}

// 204 No Content はボディが無いため json() は使えない。ステータスだけ検証する
const ensureOk = (res) => {
  if (!res.ok) throw new Error(`HTTP ${res.status}`)
}

// DELETE 専用。404（すでに存在しない）は、利用者の意図（消したい）が達成済みなので成功として扱う。
// 別タブで削除済み・二重クリックなどで起きる。失敗扱いにすると、DB には無いカードが画面に残り続ける
const ensureDeleted = (res) => {
  if (res.status === 404) return
  ensureOk(res)
}

export const fetchLists = () =>
  fetch(`${BASE}/lists`).then(json)

export const createList = (title) =>
  fetch(`${BASE}/lists`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ title }),
  }).then(json)

export const updateList = (id, title) =>
  fetch(`${BASE}/lists/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ title }),
  }).then(json)

export const deleteList = (id) =>
  fetch(`${BASE}/lists/${id}`, { method: 'DELETE' }).then(ensureDeleted)
