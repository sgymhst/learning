import { useCallback, useEffect, useRef, useState } from 'react'
import { fetchLists, createList, updateList, deleteList } from './api/listsApi'
import { createCard, updateCard, deleteCard, moveCard, setCardCompleted } from './api/cardsApi'
import Header from './components/Header/Header'
import Board from './components/Board/Board'
import CardModal from './components/CardModal/CardModal'
import ConfirmDialog from './components/ConfirmDialog/ConfirmDialog'
import Notifications from './components/Notifications/Notifications'
import styles from './App.module.css'

const MAX_NOTICES = 3

export default function App() {
  const [lists, setLists] = useState([])
  // 初回ロード失敗専用。盤面ごと差し替わるため、個別操作の失敗には使わない（notify を使う）
  const [error, setError] = useState(null)
  const [notices, setNotices] = useState([])
  const [selectedCard, setSelectedCard] = useState(null)
  const [deleteTarget, setDeleteTarget] = useState(null) // { type: 'card'|'list', id }
  // D&D の失敗時に Board を作り直すための key。SortableJS が動かした DOM を state の状態に戻す
  const [boardKey, setBoardKey] = useState(0)
  const noticeId = useRef(0)

  const notify = useCallback((message) => {
    const id = ++noticeId.current
    setNotices(prev => [...prev.slice(-(MAX_NOTICES - 1)), { id, message }])
  }, [])

  const dismissNotice = useCallback((id) => {
    setNotices(prev => prev.filter(n => n.id !== id))
  }, [])

  const loadLists = () => {
    fetchLists()
      .then(setLists)
      .catch(() => setError('データの取得に失敗しました'))
  }

  // 再試行ボタン用。error を消してから取り直す
  // （初回は error が元々 null なので、effect 内で同期的に setState しないよう分けている）
  const handleRetry = () => {
    setError(null)
    loadLists()
  }

  useEffect(() => {
    loadLists()
  }, [])

  // 失敗時は通知を出して false を返す。呼び出し側（入力フォームなど）は成功したときだけ
  // 入力欄を閉じる。例外を握りつぶすだけだと、失敗したのに入力が消えてしまう
  const attempt = async (failMessage, action) => {
    try {
      await action()
      return true
    } catch {
      notify(failMessage)
      return false
    }
  }

  const handleAddCard = (listId, { title, memo, dueDate }) =>
    attempt('カードの追加に失敗しました', async () => {
      const newCard = await createCard(listId, { title, memo, dueDate })
      setLists(prev => prev.map(list =>
        list.id === listId
          ? { ...list, cards: [...list.cards, newCard] }
          : list
      ))
    })

  const handleAddList = (title) =>
    attempt('リストの追加に失敗しました', async () => {
      const newList = await createList(title)
      setLists(prev => [...prev, { ...newList, cards: [] }])
    })

  const handleUpdateList = (id, title) =>
    attempt('リスト名の変更に失敗しました', async () => {
      const updated = await updateList(id, title)
      setLists(prev => prev.map(list =>
        list.id === id ? { ...list, title: updated.title } : list
      ))
    })

  const handleDeleteList = (id) => {
    setDeleteTarget({ type: 'list', id })
  }

  const handleCardMove = async (cardId, targetListId, targetPosition) => {
    // 移動先を特定できなかった場合は API を呼ばない（NaN などを送らない）。
    // SortableJS は既に DOM を動かしているので、Board を作り直して元に戻す
    if (cardId === null || targetListId === null) {
      notify('カードの移動先を特定できませんでした')
      setBoardKey(k => k + 1)
      return
    }

    let moved = true
    try {
      await moveCard(cardId, { targetListId, targetPosition })
    } catch {
      moved = false
      notify('カードの移動に失敗しました')
    }

    // 成功・失敗どちらでもサーバの最新状態に再同期する
    try {
      setLists(await fetchLists())
    } catch {
      notify(moved
        ? '最新の状態を取得できませんでした。画面を再読み込みしてください'
        : '最新の状態を取得できませんでした')
    }

    // 失敗時は state が変わらず React が差分なしと判断するため、DOM が戻らない。key を変えて作り直す。
    // （移動は成功したが再取得だけ失敗した場合は、作り直すと古い状態に戻ってしまうので行わない）
    if (!moved) setBoardKey(k => k + 1)
  }

  const handleUpdateCard = (id, { title, memo, dueDate }) =>
    attempt('カードの保存に失敗しました', async () => {
      const updated = await updateCard(id, { title, memo, dueDate })
      setLists(prev => prev.map(list => ({
        ...list,
        cards: list.cards.map(c => c.id === id ? { ...c, ...updated } : c),
      })))
    })

  // チェックボックスは card.completed で制御されているため、失敗して state が変わらなければ元の表示に戻る
  const handleToggleComplete = (id, completed) =>
    attempt('完了状態の変更に失敗しました', async () => {
      const updated = await setCardCompleted(id, completed)
      setLists(prev => prev.map(list => ({
        ...list,
        cards: list.cards.map(c => c.id === id ? { ...c, ...updated } : c),
      })))
    })

  const handleDeleteCard = (id) => {
    setDeleteTarget({ type: 'card', id })
  }

  const handleConfirmDelete = async () => {
    const { type, id } = deleteTarget
    setDeleteTarget(null)
    // 削除できていないので、失敗時は state を変えない
    await attempt(
      type === 'card' ? 'カードの削除に失敗しました' : 'リストの削除に失敗しました',
      async () => {
        if (type === 'card') {
          await deleteCard(id)
          setLists(prev => prev.map(list => ({
            ...list,
            cards: list.cards.filter(c => c.id !== id),
          })))
        } else {
          await deleteList(id)
          setLists(prev => prev.filter(list => list.id !== id))
        }
      },
    )
  }

  return (
    <div className={styles.app}>
      <Header lists={lists} onOpenCard={setSelectedCard} onError={notify} />
      {error ? (
        <div className={styles.error}>
          <p>{error}</p>
          <button className={styles.retryButton} onClick={handleRetry}>再試行</button>
        </div>
      ) : (
        <Board
          key={boardKey}
          lists={lists}
          onAddCard={handleAddCard}
          onAddList={handleAddList}
          onUpdateList={handleUpdateList}
          onDeleteList={handleDeleteList}
          onDeleteCard={handleDeleteCard}
          onOpenCard={setSelectedCard}
          onCardMove={handleCardMove}
          onToggleComplete={handleToggleComplete}
        />
      )}
      {selectedCard && (
        <CardModal
          card={selectedCard}
          onSave={handleUpdateCard}
          onDelete={(id) => { setDeleteTarget({ type: 'card', id }) }}
          onClose={() => setSelectedCard(null)}
        />
      )}
      {deleteTarget && (
        <ConfirmDialog
          message={deleteTarget.type === 'card' ? 'このカードを削除しますか？' : 'このリストを削除しますか？リスト内のカードもすべて削除されます。'}
          onConfirm={handleConfirmDelete}
          onCancel={() => setDeleteTarget(null)}
        />
      )}
      <Notifications notices={notices} onDismiss={dismissNotice} />
    </div>
  )
}
