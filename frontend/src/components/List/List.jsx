import Card from '../Card/Card'
import styles from './List.module.css'

export default function List({ list }) {
  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <span className={styles.title}>{list.title}</span>
      </div>
      <div className={styles.body}>
        {list.cards.map(card => (
          <Card key={card.id} card={card} />
        ))}
      </div>
    </div>
  )
}
