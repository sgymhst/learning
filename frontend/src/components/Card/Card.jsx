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
  const diff = (due - today) / (1000 * 60 * 60 * 24)
  return diff >= 0 && diff <= 2
}

function isOverdue(dateStr) {
  if (!dateStr) return false
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  return new Date(dateStr) < today
}

export default function Card({ card, onDelete, onOpen }) {
  const dateLabel = formatDate(card.dueDate)
  const overdue = isOverdue(card.dueDate)
  const dueSoon = !overdue && isDueSoon(card.dueDate)

  return (
    <div className={styles.card} onClick={() => onOpen(card)}>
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
