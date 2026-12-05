import { useEffect, useState } from 'react'
import { fetchLists, createList, updateList, deleteList } from './api/listsApi'
import { createCard, updateCard, deleteCard, moveCard, setCardCompleted } from './api/cardsApi'
import Header from './components/Header/Header'
import Board from './components/Board/Board'
import CardModal from './components/CardModal/CardModal'
import ConfirmDialog from './components/ConfirmDialog/ConfirmDialog'
import styles from './App.module.css'

export default function App() {
  const [lists, setLists] = useState([])
  const [error, setError] = useState(null)
  const [selectedCard, setSelectedCard] = useState(null)
  const [deleteTarget, setDeleteTarget] = useState(null) // { type: 'card'|'list', id }

  const loadLists = () => {
    setError(null)
    fetchLists()
      .then(setLists)
      .catch(() => setError('データの取得に失敗しました'))
  }

  useEffect(() => {
    loadLists()
  }, [])

  const handleAddCard = async (listId, { title, memo, dueDate }) => {
    const newCard = await createCard(listId, { title, memo, dueDate })
    setLists(prev => prev.map(list =>
      list.id === listId
        ? { ...list, cards: [...list.cards, newCard] }
        : list
    ))
  }

  const handleAddList = async (title) => {
    const newList = await createList(title)
    setLists(prev => [...prev, { ...newList, cards: [] }])
  }

  const handleUpdateList = async (id, title) => {
    const updated = await updateList(id, title)
    setLists(prev => prev.map(list =>
      list.id === id ? { ...list, title: updated.title } : list
    ))
  }

  const handleDeleteList = (id) => {
    setDeleteTarget({ type: 'list', id })
  }

  const handleCardMove = async (cardId, targetListId, targetPosition) => {
    await moveCard(cardId, { targetListId, targetPosition })
    // 移動後はAPIから最新状態を取得して同期
    const updated = await fetchLists()
    setLists(updated)
  }

  const handleUpdateCard = async (id, { title, memo, dueDate }) => {
    const updated = await updateCard(id, { title, memo, dueDate })
    setLists(prev => prev.map(list => ({
      ...list,
      cards: list.cards.map(c => c.id === id ? { ...c, ...updated } : c),
    })))
  }

  const handleToggleComplete = async (id, completed) => {
    const updated = await setCardCompleted(id, completed)
    setLists(prev => prev.map(list => ({
      ...list,
      cards: list.cards.map(c => c.id === id ? { ...c, ...updated } : c),
    })))
  }

  const handleDeleteCard = (id) => {
    setDeleteTarget({ type: 'card', id })
  }

  const handleConfirmDelete = async () => {
    const { type, id } = deleteTarget
    setDeleteTarget(null)
    try {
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
    } catch {
      // 削除できていないので state は変えない。再試行で最新状態を取り直す
      setError(type === 'card' ? 'カードの削除に失敗しました' : 'リストの削除に失敗しました')
    }
  }

  return (
    <div className={styles.app}>
      <Header lists={lists} onOpenCard={setSelectedCard} />
      {error ? (
        <div className={styles.error}>
          <p>{error}</p>
          <button className={styles.retryButton} onClick={loadLists}>再試行</button>
        </div>
      ) : (
        <Board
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
    </div>
  )
}
