import Card from '../Card/Card'
import ListTitle from './ListTitle'
import AddCard from '../AddCard/AddCard'
import styles from './List.module.css'

export default function List({ list, onAddCard, onUpdateList, onDeleteList, onDeleteCard, onOpenCard }) {
  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <ListTitle
          listId={list.id}
          title={list.title}
          onUpdate={onUpdateList}
          onDelete={onDeleteList}
        />
      </div>
      <div className={styles.body}>
        {list.cards.map(card => (
          <Card
            key={card.id}
            card={card}
            onDelete={onDeleteCard}
            onOpen={onOpenCard}
          />
        ))}
      </div>
      <div className={styles.footer}>
        <AddCard listId={list.id} onAdd={onAddCard} />
      </div>
    </div>
  )
}
