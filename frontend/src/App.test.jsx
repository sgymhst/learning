import { act, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import App from './App'
import * as listsApi from './api/listsApi'
import * as cardsApi from './api/cardsApi'

vi.mock('./api/listsApi')
vi.mock('./api/cardsApi')

// SortableJS は jsdom でドラッグできないため、ReactSortable だけを差し替えて onEnd を直接呼べるようにする。
// 要素ごとに最新の onEnd を覚えておき、テストから「ドロップされた」状況を再現する。
const { onEndByElement } = vi.hoisted(() => ({ onEndByElement: new WeakMap() }))
vi.mock('react-sortablejs', () => ({
  ReactSortable: ({ children, onEnd }) => (
    <div data-testid="sortable" ref={el => { if (el) onEndByElement.set(el, onEnd) }}>
      {children}
    </div>
  ),
}))

const fixtureLists = () => [
  {
    id: 1,
    title: 'ToDo',
    cards: [{ id: 11, title: 'カードA', memo: '', dueDate: null, completed: false, position: 0, listId: 1 }],
  },
  { id: 2, title: 'Doing', cards: [] },
]

const cardElement = (id) => document.querySelector(`[data-card-id="${id}"]`)

// カードをドロップした状況を再現する。toEl は evt.to（ドロップ先）、fromEl は evt.from（ドラッグ元）
const dropCard = async ({ cardId, toEl, newIndex = 0, fromEl, oldIndex }) => {
  const [firstSortable] = screen.getAllByTestId('sortable')
  const onEnd = onEndByElement.get(firstSortable)
  await act(async () => {
    onEnd({ item: cardElement(cardId), to: toEl, newIndex, from: fromEl, oldIndex })
  })
}

const renderApp = async () => {
  render(<App />)
  await screen.findByText('ToDo')
}

beforeEach(() => {
  vi.resetAllMocks()
  listsApi.fetchLists.mockImplementation(() => Promise.resolve(fixtureLists()))
})

describe('初回ロード', () => {
  it('取得に失敗した場合は全画面エラーと再試行ボタンを出し、再試行で盤面が出る', async () => {
    const user = userEvent.setup()
    listsApi.fetchLists.mockRejectedValueOnce(new Error('HTTP 500'))

    render(<App />)

    expect(await screen.findByText('データの取得に失敗しました')).toBeInTheDocument()
    expect(screen.queryByText('ToDo')).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: '再試行' }))
    expect(await screen.findByText('ToDo')).toBeInTheDocument()
    expect(screen.queryByText('データの取得に失敗しました')).not.toBeInTheDocument()
  })

  it('再試行しても失敗した場合は、全画面エラーが表示されたままになる', async () => {
    const user = userEvent.setup()
    listsApi.fetchLists.mockRejectedValue(new Error('HTTP 500'))

    render(<App />)
    await screen.findByText('データの取得に失敗しました')
    await user.click(screen.getByRole('button', { name: '再試行' }))

    await vi.waitFor(() => expect(listsApi.fetchLists).toHaveBeenCalledTimes(2))
    expect(await screen.findByText('データの取得に失敗しました')).toBeInTheDocument()
    expect(screen.queryByText('ToDo')).not.toBeInTheDocument()
  })
})

describe('個別操作の失敗: 通知を出し、盤面は消えない', () => {
  it('カード追加に失敗すると通知が出て、入力内容が残り、盤面も残る', async () => {
    const user = userEvent.setup()
    cardsApi.createCard.mockRejectedValue(new Error('HTTP 500'))
    await renderApp()

    await user.click(screen.getAllByText('＋ カードを追加')[0])
    await user.type(screen.getByPlaceholderText('カードのタイトルを入力'), '新しいカード{Enter}')

    expect(await screen.findByRole('alert')).toHaveTextContent('カードの追加に失敗しました')
    expect(screen.getByPlaceholderText('カードのタイトルを入力')).toHaveValue('新しいカード')
    expect(screen.getByText('ToDo')).toBeInTheDocument()
    expect(screen.getByText('カードA')).toBeInTheDocument()
  })

  it('カード追加に成功すると入力欄が閉じ、通知は出ない', async () => {
    const user = userEvent.setup()
    cardsApi.createCard.mockResolvedValue({
      id: 99, title: '新しいカード', memo: '', dueDate: null, completed: false, position: 1, listId: 1,
    })
    await renderApp()

    await user.click(screen.getAllByText('＋ カードを追加')[0])
    await user.type(screen.getByPlaceholderText('カードのタイトルを入力'), '新しいカード{Enter}')

    expect(await screen.findByText('新しいカード')).toBeInTheDocument()
    expect(screen.queryByPlaceholderText('カードのタイトルを入力')).not.toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('期限日を入力してカードを追加すると、createCard に dueDate が渡る（#45）', async () => {
    const user = userEvent.setup()
    cardsApi.createCard.mockResolvedValue({
      id: 99, title: '期限つき', memo: '', dueDate: '2026-12-31', completed: false, position: 1, listId: 1,
    })
    await renderApp()

    await user.click(screen.getAllByText('＋ カードを追加')[0])
    await user.type(screen.getByPlaceholderText('カードのタイトルを入力'), '期限つき')
    await user.type(screen.getByTitle('期限日（任意）'), '2026-12-31')
    await user.click(screen.getByRole('button', { name: '追加' }))

    await waitFor(() => expect(cardsApi.createCard).toHaveBeenCalledWith(
      1, { title: '期限つき', memo: '', dueDate: '2026-12-31' },
    ))
  })

  it('期限日を入力しないでカードを追加すると、dueDate は null で渡る', async () => {
    const user = userEvent.setup()
    cardsApi.createCard.mockResolvedValue({
      id: 99, title: '期限なし', memo: '', dueDate: null, completed: false, position: 1, listId: 1,
    })
    await renderApp()

    await user.click(screen.getAllByText('＋ カードを追加')[0])
    await user.type(screen.getByPlaceholderText('カードのタイトルを入力'), '期限なし{Enter}')

    await waitFor(() => expect(cardsApi.createCard).toHaveBeenCalledWith(
      1, { title: '期限なし', memo: '', dueDate: null },
    ))
  })

  it('リスト追加に失敗すると通知が出て、入力内容が残り、盤面も残る', async () => {
    const user = userEvent.setup()
    listsApi.createList.mockRejectedValue(new Error('HTTP 500'))
    await renderApp()

    await user.click(screen.getByText('＋ リストを追加'))
    await user.type(screen.getByPlaceholderText('リストのタイトルを入力'), '新しいリスト{Enter}')

    expect(await screen.findByRole('alert')).toHaveTextContent('リストの追加に失敗しました')
    expect(screen.getByPlaceholderText('リストのタイトルを入力')).toHaveValue('新しいリスト')
    expect(screen.getByText('ToDo')).toBeInTheDocument()
  })

  it('リスト名の変更に失敗すると通知が出て、表示は元の名前のまま', async () => {
    const user = userEvent.setup()
    listsApi.updateList.mockRejectedValue(new Error('HTTP 500'))
    await renderApp()

    await user.dblClick(screen.getByText('ToDo'))
    const input = screen.getByDisplayValue('ToDo')
    await user.clear(input)
    await user.type(input, '変更後{Enter}')

    expect(await screen.findByRole('alert')).toHaveTextContent('リスト名の変更に失敗しました')
    expect(screen.getByText('ToDo')).toBeInTheDocument()
    expect(screen.queryByText('変更後')).not.toBeInTheDocument()
  })

  it('リスト名の変更に失敗した後に編集を開き直すと、失敗した文字列ではなくサーバ上の名前から始まる', async () => {
    const user = userEvent.setup()
    listsApi.updateList.mockRejectedValue(new Error('HTTP 500'))
    await renderApp()

    await user.dblClick(screen.getByText('ToDo'))
    const input = screen.getByDisplayValue('ToDo')
    await user.clear(input)
    await user.type(input, '変更後{Enter}')
    await screen.findByRole('alert')

    await user.dblClick(screen.getByText('ToDo'))
    expect(screen.getByDisplayValue('ToDo')).toBeInTheDocument()
    expect(screen.queryByDisplayValue('変更後')).not.toBeInTheDocument()
  })

  it('完了切替に失敗すると通知が出て、チェックは元の状態のまま', async () => {
    const user = userEvent.setup()
    cardsApi.setCardCompleted.mockRejectedValue(new Error('HTTP 500'))
    await renderApp()

    await user.click(screen.getByRole('checkbox'))

    expect(await screen.findByRole('alert')).toHaveTextContent('完了状態の変更に失敗しました')
    expect(screen.getByRole('checkbox')).not.toBeChecked()
    expect(screen.getByText('カードA')).toBeInTheDocument()
  })

  it('カード保存に失敗すると通知が出て、モーダルは開いたまま入力内容が残る', async () => {
    const user = userEvent.setup()
    cardsApi.updateCard.mockRejectedValue(new Error('HTTP 500'))
    await renderApp()

    await user.click(screen.getByText('カードA'))
    const titleInput = screen.getByDisplayValue('カードA')
    await user.type(titleInput, '（編集）')
    await user.click(screen.getByRole('button', { name: '保存' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('カードの保存に失敗しました')
    expect(screen.getByDisplayValue('カードA（編集）')).toBeInTheDocument()
  })

  it('カード削除に失敗すると通知が出て、カードは画面に残る', async () => {
    const user = userEvent.setup()
    cardsApi.deleteCard.mockRejectedValue(new Error('HTTP 500'))
    await renderApp()

    await user.click(screen.getByTitle('カードを削除'))
    await user.click(screen.getByRole('button', { name: '削除する' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('カードの削除に失敗しました')
    expect(screen.getByText('カードA')).toBeInTheDocument()
    expect(screen.getByText('ToDo')).toBeInTheDocument()
  })

  it('リスト削除に失敗すると通知が出て、盤面は消えない', async () => {
    const user = userEvent.setup()
    listsApi.deleteList.mockRejectedValue(new Error('HTTP 500'))
    await renderApp()

    await user.click(screen.getAllByTitle('リストを削除')[0])
    await user.click(screen.getByRole('button', { name: '削除する' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('リストの削除に失敗しました')
    expect(screen.getByText('ToDo')).toBeInTheDocument()
    expect(screen.getByText('Doing')).toBeInTheDocument()
  })

  it('検索に失敗すると通知が出る（「該当なし」と区別できる）', async () => {
    const user = userEvent.setup()
    cardsApi.searchCards.mockRejectedValue(new Error('HTTP 500'))
    await renderApp()

    await user.type(screen.getByPlaceholderText('カードを検索...'), 'カード')

    expect(await screen.findByRole('alert', {}, { timeout: 2000 })).toHaveTextContent('カードの検索に失敗しました')
    expect(screen.queryByText('該当するカードがありません')).not.toBeInTheDocument()
    expect(screen.getByText('ToDo')).toBeInTheDocument()
  })

  it('通知は閉じるボタンで消せる', async () => {
    const user = userEvent.setup()
    cardsApi.setCardCompleted.mockRejectedValue(new Error('HTTP 500'))
    await renderApp()

    await user.click(screen.getByRole('checkbox'))
    await screen.findByRole('alert')
    await user.click(screen.getByRole('button', { name: '通知を閉じる' }))

    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('通知は最大3件まで。古いものから消える', async () => {
    const user = userEvent.setup()
    cardsApi.setCardCompleted.mockRejectedValue(new Error('HTTP 500'))
    await renderApp()

    for (let i = 0; i < 4; i++) {
      await user.click(screen.getByRole('checkbox'))
      await waitFor(() => expect(cardsApi.setCardCompleted).toHaveBeenCalledTimes(i + 1))
    }

    await waitFor(() => expect(screen.getAllByRole('alert')).toHaveLength(3))
  })
})

describe('D&D', () => {
  it('移動に失敗すると通知を出し、サーバ状態を再取得して、Board を作り直して表示を戻す', async () => {
    cardsApi.moveCard.mockRejectedValue(new Error('HTTP 500'))
    await renderApp()
    const before = cardElement(11)
    const [, doingBody] = screen.getAllByTestId('sortable')

    await dropCard({ cardId: 11, toEl: doingBody })

    expect(await screen.findByRole('alert')).toHaveTextContent('カードの移動に失敗しました')
    expect(cardsApi.moveCard).toHaveBeenCalledWith(11, { targetListId: 2, targetPosition: 0 })
    // 初回ロード + 失敗後の再取得
    expect(listsApi.fetchLists).toHaveBeenCalledTimes(2)
    // SortableJS が動かした DOM は React の差分では戻らないため、別ノードに作り直されていること
    const after = cardElement(11)
    expect(after).not.toBe(before)
    expect(before.isConnected).toBe(false)
    expect(screen.getByText('カードA')).toBeInTheDocument()
  })

  it('移動に失敗し、再取得にも失敗した場合も、盤面は消えず表示は作り直される', async () => {
    cardsApi.moveCard.mockRejectedValue(new Error('HTTP 500'))
    await renderApp()
    listsApi.fetchLists.mockRejectedValue(new Error('HTTP 500'))
    const before = cardElement(11)
    const [, doingBody] = screen.getAllByTestId('sortable')

    await dropCard({ cardId: 11, toEl: doingBody })

    await waitFor(() => expect(screen.getAllByRole('alert')).toHaveLength(2))
    expect(screen.getByText('カードA')).toBeInTheDocument()
    expect(cardElement(11)).not.toBe(before)
  })

  it('移動に成功した場合は通知を出さず、Board を作り直さない', async () => {
    cardsApi.moveCard.mockResolvedValue({})
    await renderApp()
    const before = cardElement(11)
    const [, doingBody] = screen.getAllByTestId('sortable')

    await dropCard({ cardId: 11, toEl: doingBody, newIndex: 0 })

    await waitFor(() => expect(listsApi.fetchLists).toHaveBeenCalledTimes(2))
    expect(cardsApi.moveCard).toHaveBeenCalledWith(11, { targetListId: 2, targetPosition: 0 })
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(cardElement(11)).toBe(before)
  })

  it('同じリストの同じ位置に戻したときは、API も再取得も呼ばない（#23）', async () => {
    cardsApi.moveCard.mockResolvedValue({})
    await renderApp()
    const before = cardElement(11)
    const [todoBody] = screen.getAllByTestId('sortable')

    await dropCard({ cardId: 11, toEl: todoBody, fromEl: todoBody, oldIndex: 0, newIndex: 0 })

    expect(cardsApi.moveCard).not.toHaveBeenCalled()
    expect(listsApi.fetchLists).toHaveBeenCalledTimes(1)
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(cardElement(11)).toBe(before)
  })

  it('同じリスト内で位置が変わったときは移動 API を呼ぶ（#23 の巻き込み防止）', async () => {
    cardsApi.moveCard.mockResolvedValue({})
    await renderApp()
    const [todoBody] = screen.getAllByTestId('sortable')

    await dropCard({ cardId: 11, toEl: todoBody, fromEl: todoBody, oldIndex: 0, newIndex: 1 })

    await waitFor(() => expect(cardsApi.moveCard).toHaveBeenCalledWith(11, { targetListId: 1, targetPosition: 1 }))
  })

  it('別のリストへ移したときは、位置の数値が同じでも移動 API を呼ぶ（#23 の巻き込み防止）', async () => {
    cardsApi.moveCard.mockResolvedValue({})
    await renderApp()
    const [todoBody, doingBody] = screen.getAllByTestId('sortable')

    await dropCard({ cardId: 11, toEl: doingBody, fromEl: todoBody, oldIndex: 0, newIndex: 0 })

    await waitFor(() => expect(cardsApi.moveCard).toHaveBeenCalledWith(11, { targetListId: 2, targetPosition: 0 }))
  })

  it('移動に成功したが再取得に失敗した場合は、作り直さず再読み込みを促す', async () => {
    cardsApi.moveCard.mockResolvedValue({})
    await renderApp()
    listsApi.fetchLists.mockRejectedValue(new Error('HTTP 500'))
    const before = cardElement(11)
    const [, doingBody] = screen.getAllByTestId('sortable')

    await dropCard({ cardId: 11, toEl: doingBody })

    expect(await screen.findByRole('alert')).toHaveTextContent('画面を再読み込みしてください')
    // 作り直すとサーバ上は移動済みなのに古い位置へ戻してしまう
    expect(cardElement(11)).toBe(before)
  })

  it('移動先のリストを特定できない場合は、API を呼ばず（NaN を送らず）表示を戻す', async () => {
    await renderApp()
    const before = cardElement(11)

    // data-list-id を持つ祖先が無い要素（closest が null を返す）にドロップされた状況
    await dropCard({ cardId: 11, toEl: document.body })

    expect(await screen.findByRole('alert')).toHaveTextContent('カードの移動先を特定できませんでした')
    expect(cardsApi.moveCard).not.toHaveBeenCalled()
    expect(cardElement(11)).not.toBe(before)
  })

  it('data-list-id が数値でない場合も API を呼ばない', async () => {
    await renderApp()
    const broken = document.createElement('div')
    broken.dataset.listId = 'abc'
    document.body.appendChild(broken)

    await dropCard({ cardId: 11, toEl: broken })

    expect(cardsApi.moveCard).not.toHaveBeenCalled()
    expect(await screen.findByRole('alert')).toBeInTheDocument()
    broken.remove()
  })
})
