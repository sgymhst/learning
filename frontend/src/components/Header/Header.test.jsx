import { act, render, screen } from '@testing-library/react'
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

// 応答の順序をテスト側で制御するための、外から解決できる Promise
const deferred = () => {
  let resolve, reject
  const promise = new Promise((res, rej) => { resolve = res; reject = rej })
  return { promise, resolve, reject }
}

describe('Header の検索: 検索中の表示（#24）', () => {
  it('入力してから応答が返るまで「検索中...」を表示し、返ったら結果に置き換える', async () => {
    const pending = deferred()
    cardsApi.searchCards.mockReturnValue(pending.promise)
    const { user, input } = setup()

    await user.type(input, '買')

    // デバウンス中でも、検索が通信中でも出ている
    expect(screen.getByText('検索中...')).toBeInTheDocument()
    await vi.waitFor(() => expect(cardsApi.searchCards).toHaveBeenCalledWith('買'))
    expect(screen.getByText('検索中...')).toBeInTheDocument()

    await act(async () => pending.resolve([card(1, '買い物')]))

    expect(screen.queryByText('検索中...')).not.toBeInTheDocument()
    expect(screen.getByText('買い物')).toBeInTheDocument()
  })

  it('結果が0件で返ったら「検索中...」を消し、「該当するカードがありません」を出す', async () => {
    const pending = deferred()
    cardsApi.searchCards.mockReturnValue(pending.promise)
    const { user, input } = setup()

    await user.type(input, 'zzz')
    await vi.waitFor(() => expect(cardsApi.searchCards).toHaveBeenCalledWith('zzz'))
    await act(async () => pending.resolve([]))

    expect(screen.queryByText('検索中...')).not.toBeInTheDocument()
    expect(screen.getByText('該当するカードがありません')).toBeInTheDocument()
  })

  it('検索に失敗したら「検索中...」を消す', async () => {
    const pending = deferred()
    cardsApi.searchCards.mockReturnValue(pending.promise)
    const { user, input } = setup()

    await user.type(input, '買')
    await vi.waitFor(() => expect(cardsApi.searchCards).toHaveBeenCalled())
    await act(async () => pending.reject(new Error('HTTP 500')))

    expect(screen.queryByText('検索中...')).not.toBeInTheDocument()
  })

  it('空白だけの入力では「検索中...」を出さない', async () => {
    const { user, input } = setup()

    await user.type(input, '   ')

    expect(screen.queryByText('検索中...')).not.toBeInTheDocument()
  })

  it('入力を空にしたら「検索中...」を消し、その後に古い応答が届いても出し直さない', async () => {
    const pending = deferred()
    cardsApi.searchCards.mockReturnValue(pending.promise)
    const { user, input } = setup()

    await user.type(input, '買')
    await vi.waitFor(() => expect(cardsApi.searchCards).toHaveBeenCalled())
    await user.clear(input)
    expect(screen.queryByText('検索中...')).not.toBeInTheDocument()

    await act(async () => pending.resolve([card(1, '古い結果')]))
    expect(screen.queryByText('検索中...')).not.toBeInTheDocument()
    expect(screen.queryByText('古い結果')).not.toBeInTheDocument()
  })

  it('古いクエリの応答が先に届いても、新しいクエリの応答が返るまで「検索中...」を消さない', async () => {
    const forA = deferred()
    const forAb = deferred()
    cardsApi.searchCards.mockImplementation(q => (q === 'a' ? forA.promise : forAb.promise))
    const { user, input } = setup()

    await user.type(input, 'a')
    await vi.waitFor(() => expect(cardsApi.searchCards).toHaveBeenCalledWith('a'))
    await user.type(input, 'b')
    await vi.waitFor(() => expect(cardsApi.searchCards).toHaveBeenCalledWith('ab'))

    await act(async () => forA.resolve([card(1, '古い結果')]))
    expect(screen.getByText('検索中...')).toBeInTheDocument()
    expect(screen.queryByText('古い結果')).not.toBeInTheDocument()

    await act(async () => forAb.resolve([card(2, '新しい結果')]))
    expect(screen.queryByText('検索中...')).not.toBeInTheDocument()
    expect(screen.getByText('新しい結果')).toBeInTheDocument()
  })

  it('結果を選んだら「検索中...」は残らない', async () => {
    cardsApi.searchCards.mockResolvedValue([card(1, '買い物')])
    const { user, input } = setup()

    await user.type(input, '買')
    await user.click(await screen.findByRole('button', { name: /買い物/ }))

    expect(screen.queryByText('検索中...')).not.toBeInTheDocument()
  })
})

describe('Header の検索: 古い応答の扱い（#75）', () => {
  it('入力を消した後に古い応答が届いても、ドロップダウンを開かない', async () => {
    const first = deferred()
    cardsApi.searchCards.mockReturnValueOnce(first.promise)
    const { user, input } = setup()

    await user.type(input, 'a')
    await vi.waitFor(() => expect(cardsApi.searchCards).toHaveBeenCalledWith('a'))
    await user.clear(input)
    await act(async () => first.resolve([card(1, '古い結果')]))

    expect(input).toHaveValue('')
    expect(screen.queryByText('古い結果')).not.toBeInTheDocument()
  })

  it('後から届いた古いクエリの応答で、新しいクエリの結果を上書きしない', async () => {
    const forA = deferred()
    const forAb = deferred()
    cardsApi.searchCards.mockImplementation(q => (q === 'a' ? forA.promise : forAb.promise))
    const { user, input } = setup()

    await user.type(input, 'a')
    await vi.waitFor(() => expect(cardsApi.searchCards).toHaveBeenCalledWith('a'))
    await user.type(input, 'b')
    await vi.waitFor(() => expect(cardsApi.searchCards).toHaveBeenCalledWith('ab'))

    await act(async () => forAb.resolve([card(2, '新しい結果')]))
    expect(await screen.findByText('新しい結果')).toBeInTheDocument()

    await act(async () => forA.resolve([card(1, '古い結果')]))
    expect(screen.getByText('新しい結果')).toBeInTheDocument()
    expect(screen.queryByText('古い結果')).not.toBeInTheDocument()
  })

  it('古いクエリの検索が失敗しても、通知しない', async () => {
    const forA = deferred()
    cardsApi.searchCards.mockImplementation(q => (q === 'a' ? forA.promise : new Promise(() => {})))
    const { user, input, onError } = setup()

    await user.type(input, 'a')
    await vi.waitFor(() => expect(cardsApi.searchCards).toHaveBeenCalledWith('a'))
    await user.type(input, 'b')
    await vi.waitFor(() => expect(cardsApi.searchCards).toHaveBeenCalledWith('ab'))
    await act(async () => forA.reject(new Error('HTTP 500')))

    expect(onError).not.toHaveBeenCalled()
  })
})
