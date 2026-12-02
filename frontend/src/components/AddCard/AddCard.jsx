import { useState } from 'react'
import styles from './AddCard.module.css'

export default function AddCard({ listId, onAdd }) {
  const [isOpen, setIsOpen] = useState(false)
  const [title, setTitle] = useState('')

  const handleSubmit = async () => {
    if (!title.trim()) return
    await onAdd(listId, { title: title.trim(), memo: '' })
    setTitle('')
    setIsOpen(false)
  }

  const handleKeyDown = (e) => {
    if (e.key === 'Enter') handleSubmit()
    if (e.key === 'Escape') {
      setTitle('')
      setIsOpen(false)
    }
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
      <div className={styles.actions}>
        <button className={styles.submitBtn} onClick={handleSubmit}>追加</button>
        <button className={styles.cancelBtn} onClick={() => { setTitle(''); setIsOpen(false) }}>✕</button>
      </div>
    </div>
  )
}
