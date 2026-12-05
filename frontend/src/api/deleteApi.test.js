import { afterEach, describe, expect, it, vi } from 'vitest'
import { deleteCard } from './cardsApi'
import { deleteList } from './listsApi'

const stubFetch = (status) => {
  const fetchMock = vi.fn().mockResolvedValue(new Response(null, { status }))
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe.each([
  ['deleteCard', deleteCard, '/api/cards/5'],
  ['deleteList', deleteList, '/api/lists/5'],
])('%s', (_name, del, url) => {
  it('DELETE リクエストを送る', async () => {
    const fetchMock = stubFetch(204)
    await del(5)
    expect(fetchMock).toHaveBeenCalledWith(url, { method: 'DELETE' })
  })

  it('204 は成功', async () => {
    stubFetch(204)
    await expect(del(5)).resolves.toBeUndefined()
  })

  it('404（すでに存在しない）は成功として扱う', async () => {
    stubFetch(404)
    await expect(del(5)).resolves.toBeUndefined()
  })

  it.each([400, 500, 502])('%i は失敗として例外を投げる', async (status) => {
    stubFetch(status)
    await expect(del(5)).rejects.toThrow(`HTTP ${status}`)
  })

  it('通信自体が失敗した場合も例外を投げる', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))
    await expect(del(5)).rejects.toThrow('Failed to fetch')
  })
})
