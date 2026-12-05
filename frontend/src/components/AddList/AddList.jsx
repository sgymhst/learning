import { useState } from 'react'
import styles from './AddList.module.css'

export default function AddList({ onAdd }) {
  const [isOpen, setIsOpen] = useState(false)
  const [title, setTitle] = useState('')

  const handleSubmit = async () => {
    if (!title.trim()) return
    const ok = await onAdd(title.trim())
    // 失敗したときは入力内容を残し、そのまま再試行できるようにする
    if (!ok) return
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
        ＋ リストを追加
      </button>
    )
  }

  return (
    <div className={styles.form}>
      <input
        className={styles.input}
        type="text"
        placeholder="リストのタイトルを入力"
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
