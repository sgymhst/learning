import { useEffect } from 'react'
import styles from './ConfirmDialog.module.css'

export default function ConfirmDialog({ message, onConfirm, onCancel }) {
  // フォーカスがダイアログ外（背景クリック後など）にあっても Escape で閉じられるよう、document で受ける
  useEffect(() => {
    const handleKeyDown = (e) => {
      if (e.key === 'Escape') onCancel()
    }
    document.addEventListener('keydown', handleKeyDown)
    return () => document.removeEventListener('keydown', handleKeyDown)
  }, [onCancel])

  return (
    <div className={styles.overlay} onClick={onCancel}>
      <div className={styles.dialog} onClick={e => e.stopPropagation()}>
        <p className={styles.message}>{message}</p>
        <div className={styles.actions}>
          {/* 破壊的な操作ではなく「キャンセル」に初期フォーカスを置く（Enter の押し間違いで消えない） */}
          <button className={styles.cancelBtn} onClick={onCancel} autoFocus>キャンセル</button>
          <button className={styles.confirmBtn} onClick={onConfirm}>削除する</button>
        </div>
      </div>
    </div>
  )
}
