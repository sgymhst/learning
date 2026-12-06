import styles from './Card.module.css'

function formatDate(dateStr) {
  if (!dateStr) return null
  const [year, month, day] = dateStr.split('-')
  return `${year}/${month}/${day}`
}

function isDueSoon(dateStr) {
  if (!dateStr) return false
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  const due = new Date(dateStr)
  const diff = (due.getTime() - today.getTime()) / (1000 * 60 * 60 * 24)
  return diff >= 0 && diff <= 2
}

function isOverdue(dateStr) {
  if (!dateStr) return false
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  return new Date(dateStr) < today
}

export default function Card({ card, onDelete, onOpen, onToggleComplete }) {
  const dateLabel = formatDate(card.dueDate)
  // 完了済みカードは期限切れ・期限間近の警告色を出さない
  const overdue = !card.completed && isOverdue(card.dueDate)
  const dueSoon = !card.completed && !overdue && isDueSoon(card.dueDate)

  return (
    <div
      className={`${styles.card} ${card.completed ? styles.completed : ''}`}
      onClick={() => onOpen(card)}
    >
      <input
        type="checkbox"
        className={styles.checkbox}
        checked={card.completed}
        onClick={e => e.stopPropagation()}
        onChange={e => onToggleComplete(card.id, e.target.checked)}
        title={card.completed ? '未完了に戻す' : '完了としてマーク'}
      />
      <div className={styles.body}>
        <span className={styles.title}>{card.title}</span>
        {dateLabel && (
          <span className={`${styles.dueDate} ${overdue ? styles.overdue : dueSoon ? styles.dueSoon : ''}`}>
            📅 {dateLabel}
          </span>
        )}
      </div>
      <button
        className={styles.deleteBtn}
        onClick={e => { e.stopPropagation(); onDelete(card.id) }}
        title="カードを削除"
      >
        ✕
      </button>
    </div>
  )
}
