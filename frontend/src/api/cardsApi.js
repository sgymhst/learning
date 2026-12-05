const BASE = '/api'

const json = (res) => {
  if (!res.ok) throw new Error(`HTTP ${res.status}`)
  return res.json()
}

// 204 No Content はボディが無いため json() は使えない。ステータスだけ検証する
const ensureOk = (res) => {
  if (!res.ok) throw new Error(`HTTP ${res.status}`)
}

export const createCard = (listId, { title, memo, dueDate }) =>
  fetch(`${BASE}/lists/${listId}/cards`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ title, memo, dueDate: dueDate || null }),
  }).then(json)

export const updateCard = (id, { title, memo, dueDate }) =>
  fetch(`${BASE}/cards/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ title, memo, dueDate: dueDate || null }),
  }).then(json)

export const deleteCard = (id) =>
  fetch(`${BASE}/cards/${id}`, { method: 'DELETE' }).then(ensureOk)

export const moveCard = (id, { targetListId, targetPosition }) =>
  fetch(`${BASE}/cards/${id}/move`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ targetListId, targetPosition }),
  }).then(json)

export const setCardCompleted = (id, completed) =>
  fetch(`${BASE}/cards/${id}/complete`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ completed }),
  }).then(json)

export const searchCards = (q) =>
  fetch(`${BASE}/cards/search?q=${encodeURIComponent(q)}`).then(json)
