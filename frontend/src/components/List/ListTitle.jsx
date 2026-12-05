import { useState } from 'react'
import styles from './ListTitle.module.css'

export default function ListTitle({ listId, title, onUpdate, onDelete }) {
  const [isEditing, setIsEditing] = useState(false)
  const [draft, setDraft] = useState(title)

  const handleSubmit = async () => {
    if (!draft.trim()) {
      setDraft(title)
      setIsEditing(false)
      return
    }
    if (draft.trim() !== title) {
      const ok = await onUpdate(listId, draft.trim())
      // 失敗したときはサーバ上の名前のまま。編集中の文字列を捨てて表示と食い違わないようにする
      if (!ok) setDraft(title)
    }
    setIsEditing(false)
  }

  const handleKeyDown = (e) => {
    if (e.key === 'Enter') handleSubmit()
    if (e.key === 'Escape') {
      setDraft(title)
      setIsEditing(false)
    }
  }

  if (isEditing) {
    return (
      <input
        className={styles.input}
        value={draft}
        onChange={e => setDraft(e.target.value)}
        onBlur={handleSubmit}
        onKeyDown={handleKeyDown}
        autoFocus
      />
    )
  }

  return (
    <div className={styles.row}>
      <span
        className={styles.title}
        onDoubleClick={() => setIsEditing(true)}
        title="ダブルクリックで編集"
      >
        {title}
      </span>
      <button className={styles.deleteBtn} onClick={() => onDelete(listId)} title="リストを削除">
        ✕
      </button>
    </div>
  )
}
