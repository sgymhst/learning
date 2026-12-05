import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import Header from './Header'
import * as cardsApi from '../../api/cardsApi'

vi.mock('../../api/cardsApi')

const lists = [{ id: 1, title: 'ToDo', cards: [] }]
const card = (id, title) => ({ id, title, memo: '', dueDate: null, completed: false, position: 0, listId: 1 })

const setup = () => {
  const onOpenCard = vi.fn()
  const onError = vi.fn()
  const user = userEvent.setup()
  render(<Header lists={lists} onOpenCard={onOpenCard} onError={onError} />)
  return { user, onOpenCard, onError, input: screen.getByPlaceholderText('カードを検索...') }
}

beforeEach(() => {
  vi.resetAllMocks()
})

describe('Header の検索', () => {
  it('入力すると検索して結果（カード名とリスト名）を表示する', async () => {
    cardsApi.searchCards.mockResolvedValue([card(1, '買い物')])
    const { user, input } = setup()

    await user.type(input, '買い')

    expect(await screen.findByText('買い物')).toBeInTheDocument()
    expect(screen.getByText('ToDo')).toBeInTheDocument()
    expect(cardsApi.searchCards).toHaveBeenLastCalledWith('買い')
  })

  it('結果が空のときは「該当するカードがありません」を表示する', async () => {
    cardsApi.searchCards.mockResolvedValue([])
    const { user, input } = setup()

    await user.type(input, 'zzz')

    expect(await screen.findByText('該当するカードがありません')).toBeInTheDocument()
  })

  it('空白だけの入力では検索しない', async () => {
    const { user, input } = setup()

    await user.type(input, '   ')
    await new Promise(resolve => setTimeout(resolve, 400))

    expect(cardsApi.searchCards).not.toHaveBeenCalled()
    expect(screen.queryByText('該当するカードがありません')).not.toBeInTheDocument()
  })

  it('結果を選ぶとカードを開き、入力欄と結果を閉じる', async () => {
    cardsApi.searchCards.mockResolvedValue([card(1, '買い物')])
    const { user, input, onOpenCard } = setup()

    await user.type(input, '買い')
    await user.click(await screen.findByRole('button', { name: /買い物/ }))

    expect(onOpenCard).toHaveBeenCalledWith(expect.objectContaining({ id: 1, title: '買い物' }))
    expect(input).toHaveValue('')
    expect(screen.queryByText('買い物')).not.toBeInTheDocument()
  })

  it('結果を選んだあと入力欄に戻っても、前回の結果は再表示されない', async () => {
    cardsApi.searchCards.mockResolvedValue([card(1, '買い物')])
    const { user, input } = setup()

    await user.type(input, '買い')
    await user.click(await screen.findByRole('button', { name: /買い物/ }))
    await user.click(input)

    expect(screen.queryByText('買い物')).not.toBeInTheDocument()
  })

  it('入力を空にすると結果を閉じる', async () => {
    cardsApi.searchCards.mockResolvedValue([card(1, '買い物')])
    const { user, input } = setup()

    await user.type(input, '買い')
    await screen.findByText('買い物')
    await user.clear(input)

    expect(screen.queryByText('買い物')).not.toBeInTheDocument()
  })

  it('入力を空にして打ち直したとき、検索が返るまで前回の結果を出さない', async () => {
    cardsApi.searchCards.mockResolvedValueOnce([card(1, '買い物')])
    const { user, input } = setup()

    await user.type(input, '買')
    await screen.findByText('買い物')
    await user.clear(input)

    // 2回目の検索は返ってこない状況（デバウンス中・通信中）にする
    cardsApi.searchCards.mockReturnValue(new Promise(() => {}))
    await user.type(input, '本')

    expect(screen.queryByText('買い物')).not.toBeInTheDocument()
  })

  it('検索に失敗すると onError で通知し、結果は閉じる', async () => {
    cardsApi.searchCards.mockRejectedValue(new Error('HTTP 500'))
    const { user, input, onError } = setup()

    await user.type(input, '買')

    await vi.waitFor(() => expect(onError).toHaveBeenCalledWith('カードの検索に失敗しました'))
    expect(screen.queryByText('該当するカードがありません')).not.toBeInTheDocument()
  })
})
