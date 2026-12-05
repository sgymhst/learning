import { useEffect } from 'react'
import styles from './Notifications.module.css'

const AUTO_DISMISS_MS = 6000

function Notice({ notice, onDismiss }) {
  useEffect(() => {
    const timer = setTimeout(() => onDismiss(notice.id), AUTO_DISMISS_MS)
    return () => clearTimeout(timer)
  }, [notice.id, onDismiss])

  return (
    <div className={styles.notice} role="alert">
      <span className={styles.message}>{notice.message}</span>
      <button
        className={styles.close}
        onClick={() => onDismiss(notice.id)}
        aria-label="通知を閉じる"
      >
        ✕
      </button>
    </div>
  )
}

/**
 * 個別操作の失敗を伝える通知。盤面を置き換えず、画面の隅に重ねて表示する。
 * （盤面ごと差し替わる全画面エラーは、初回ロード失敗にだけ使う）
 */
export default function Notifications({ notices, onDismiss }) {
  if (notices.length === 0) return null
  return (
    <div className={styles.container}>
      {notices.map(notice => (
        <Notice key={notice.id} notice={notice} onDismiss={onDismiss} />
      ))}
    </div>
  )
}
