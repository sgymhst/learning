import styles from './Card.module.css'

export default function Card({ card, onDelete, onOpen }) {
  return (
    <div className={styles.card} onClick={() => onOpen(card)}>
      <span className={styles.title}>{card.title}</span>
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
