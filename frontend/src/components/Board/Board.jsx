import List from '../List/List'
import styles from './Board.module.css'

export default function Board({ lists }) {
  return (
    <div className={styles.board}>
      {lists.map(list => (
        <List key={list.id} list={list} />
      ))}
    </div>
  )
}
