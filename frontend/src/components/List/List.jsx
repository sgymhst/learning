import { ReactSortable } from 'react-sortablejs'
import Card from '../Card/Card'
import ListTitle from './ListTitle'
import AddCard from '../AddCard/AddCard'
import { toId } from '../../utils/toId'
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
          // 持ち上げて同じリストの同じ位置に戻しただけなら、何も変わっていないので API を呼ばない
          if (evt.from && evt.from === evt.to && evt.oldIndex === evt.newIndex) return
          // 特定できない場合は NaN ではなく null を渡す。呼び出し側は API を呼ばずに表示を戻す
          const cardId = toId(evt.item?.dataset?.cardId)
          const toListId = toId(evt.to?.closest('[data-list-id]')?.getAttribute('data-list-id'))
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
