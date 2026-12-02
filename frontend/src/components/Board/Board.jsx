import List from '../List/List'
import AddList from '../AddList/AddList'
import styles from './Board.module.css'

export default function Board({ lists, onAddCard, onAddList, onUpdateList, onDeleteList, onDeleteCard, onOpenCard, onCardMove }) {
  return (
    <div className={styles.board}>
      {lists.map(list => (
        <List
          key={list.id}
          list={list}
          onAddCard={onAddCard}
          onUpdateList={onUpdateList}
          onDeleteList={onDeleteList}
          onDeleteCard={onDeleteCard}
          onOpenCard={onOpenCard}
          onCardMove={onCardMove}
        />
      ))}
      <AddList onAdd={onAddList} />
    </div>
  )
}
