import { ReactSortable } from 'react-sortablejs'
import Card from '../Card/Card'
import ListTitle from './ListTitle'
import AddCard from '../AddCard/AddCard'
import styles from './List.module.css'

export default function List({ list, onAddCard, onUpdateList, onDeleteList, onDeleteCard, onOpenCard, onCardMove, onToggleComplete }) {
  return (
    <div className={styles.container} data-list-id={list.id}>
      <div className={styles.header}>
        <ListTitle
          listId={list.id}
          title={list.title}
          onUpdate={onUpdateList}
          onDelete={onDeleteList}
        />
      </div>
      <ReactSortable
        className={styles.body}
        list={list.cards}
        setList={() => {}}
        group="cards"
        animation={150}
        ghostClass={styles.ghost}
        onEnd={(evt) => {
          const cardId = Number(evt.item.dataset.cardId)
          const toListId = Number(evt.to.closest('[data-list-id]').dataset.listId)
          const toPosition = evt.newIndex
          onCardMove(cardId, toListId, toPosition)
        }}
      >
        {list.cards.map(card => (
          <div key={card.id} data-card-id={card.id}>
            <Card
              card={card}
              onDelete={onDeleteCard}
              onOpen={onOpenCard}
              onToggleComplete={onToggleComplete}
            />
          </div>
        ))}
      </ReactSortable>
      <div className={styles.footer}>
        <AddCard listId={list.id} onAdd={onAddCard} />
      </div>
    </div>
  )
}
