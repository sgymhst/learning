import styles from './Card.module.css'

export default function Card({ card }) {
  return (
    <div className={styles.card}>
      <span className={styles.title}>{card.title}</span>
    </div>
  )
}
