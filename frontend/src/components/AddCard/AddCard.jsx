import { useState } from 'react'
import styles from './AddCard.module.css'

export default function AddCard({ listId, onAdd }) {
  const [isOpen, setIsOpen] = useState(false)
  const [title, setTitle] = useState('')
  const [dueDate, setDueDate] = useState('')

  const reset = () => {
    setTitle('')
    setDueDate('')
    setIsOpen(false)
  }

  const handleSubmit = async () => {
    if (!title.trim()) return
    const ok = await onAdd(listId, { title: title.trim(), memo: '', dueDate: dueDate || null })
    // 失敗したときは入力内容を残し、そのまま再試行できるようにする
    if (ok) reset()
  }

  const handleKeyDown = (e) => {
    if (e.key === 'Enter') handleSubmit()
    if (e.key === 'Escape') reset()
  }

  if (!isOpen) {
    return (
      <button className={styles.addBtn} onClick={() => setIsOpen(true)}>
        ＋ カードを追加
      </button>
    )
  }

  return (
    <div className={styles.form}>
      <input
        className={styles.input}
        type="text"
        placeholder="カードのタイトルを入力"
        value={title}
        onChange={e => setTitle(e.target.value)}
        onKeyDown={handleKeyDown}
        autoFocus
      />
      <input
        className={styles.dateInput}
        type="date"
        value={dueDate}
        onChange={e => setDueDate(e.target.value)}
        title="期限日（任意）"
      />
      <div className={styles.actions}>
        <button className={styles.submitBtn} onClick={handleSubmit}>追加</button>
        <button className={styles.cancelBtn} onClick={reset}>✕</button>
      </div>
    </div>
  )
}
