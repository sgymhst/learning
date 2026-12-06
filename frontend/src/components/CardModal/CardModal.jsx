import { useState } from 'react'
import styles from './CardModal.module.css'

export default function CardModal({ card, onSave, onDelete, onClose }) {
  const [title, setTitle] = useState(card.title)
  const [memo, setMemo] = useState(card.memo ?? '')
  const [dueDate, setDueDate] = useState(card.dueDate ?? '')

  const handleSave = async () => {
    if (!title.trim()) return
    const ok = await onSave(card.id, { title: title.trim(), memo, dueDate: dueDate || null })
    // 失敗したときはモーダルを開いたままにし、入力内容を失わない
    if (ok) onClose()
  }

  const handleDelete = () => {
    onDelete(card.id)
    onClose()
  }

  const handleKeyDown = (e) => {
    if (e.key === 'Escape') onClose()
  }

  return (
    <div className={styles.overlay} onClick={onClose} onKeyDown={handleKeyDown}>
      <div className={styles.modal} onClick={e => e.stopPropagation()}>
        <button className={styles.closeBtn} onClick={onClose}>✕</button>

        <div className={styles.field}>
          <label className={styles.label} htmlFor="card-modal-title">タイトル</label>
          <input
            id="card-modal-title"
            className={styles.titleInput}
            type="text"
            value={title}
            onChange={e => setTitle(e.target.value)}
            autoFocus
          />
        </div>

        <div className={styles.field}>
          <label className={styles.label} htmlFor="card-modal-due-date">期限日</label>
          <input
            id="card-modal-due-date"
            className={styles.dateInput}
            type="date"
            value={dueDate}
            onChange={e => setDueDate(e.target.value)}
          />
        </div>

        <div className={styles.field}>
          <label className={styles.label} htmlFor="card-modal-memo">メモ</label>
          <textarea
            id="card-modal-memo"
            className={styles.memoInput}
            value={memo}
            onChange={e => setMemo(e.target.value)}
            placeholder="メモを追加..."
            rows={5}
          />
        </div>

        <div className={styles.actions}>
          <button className={styles.saveBtn} onClick={handleSave}>保存</button>
          <button className={styles.deleteBtn} onClick={handleDelete}>削除</button>
        </div>
      </div>
    </div>
  )
}
