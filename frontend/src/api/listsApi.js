const BASE = '/api'

const json = (res) => {
  if (!res.ok) throw new Error(`HTTP ${res.status}`)
  return res.json()
}

// 204 No Content はボディが無いため json() は使えない。ステータスだけ検証する
const ensureOk = (res) => {
  if (!res.ok) throw new Error(`HTTP ${res.status}`)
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
  fetch(`${BASE}/lists/${id}`, { method: 'DELETE' }).then(ensureOk)
