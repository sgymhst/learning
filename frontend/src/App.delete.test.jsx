import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import App from './App'

// API モジュールはモックせず、fetch だけを差し替える。
// 「API 層が DELETE の 404 をどう解釈し、画面がどう変わるか」を通しで確認する（Issue #61）。
vi.mock('react-sortablejs', () => ({
  ReactSortable: ({ children }) => <div>{children}</div>,
}))

const lists = () => [
  {
    id: 1,
    title: 'ToDo',
    cards: [{ id: 11, title: 'カードA', memo: '', dueDate: null, completed: false, position: 0, listId: 1 }],
  },
  { id: 2, title: 'Doing', cards: [] },
]

const stubBackend = (deleteStatus) => {
  vi.stubGlobal('fetch', vi.fn((url, init) => {
    if (init?.method === 'DELETE') return Promise.resolve(new Response(null, { status: deleteStatus }))
    return Promise.resolve(Response.json(lists()))
  }))
}

beforeEach(() => {
  vi.useRealTimers()
})

afterEach(() => {
  vi.unstubAllGlobals()
})

describe.each([
  ['カード', 'カードを削除', 'カードA'],
  ['リスト', 'リストを削除', 'ToDo'],
])('%s削除', (_label, buttonTitle, targetText) => {
  const deleteFirst = async (user) => {
    await screen.findByText('ToDo')
    await user.click(screen.getAllByTitle(buttonTitle)[0])
    await user.click(screen.getByRole('button', { name: '削除する' }))
  }

  it('204: 画面から消え、通知は出ない', async () => {
    stubBackend(204)
    const user = userEvent.setup()
    render(<App />)

    await deleteFirst(user)

    await vi.waitFor(() => expect(screen.queryByText(targetText)).not.toBeInTheDocument())
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('404（別タブで削除済みなど）: 成功扱いで画面から消え、通知は出ない', async () => {
    stubBackend(404)
    const user = userEvent.setup()
    render(<App />)

    await deleteFirst(user)

    await vi.waitFor(() => expect(screen.queryByText(targetText)).not.toBeInTheDocument())
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('500: 失敗として通知が出て、画面には残る', async () => {
    stubBackend(500)
    const user = userEvent.setup()
    render(<App />)

    await deleteFirst(user)

    expect(await screen.findByRole('alert')).toHaveTextContent('削除に失敗しました')
    expect(screen.getByText(targetText)).toBeInTheDocument()
  })
})
