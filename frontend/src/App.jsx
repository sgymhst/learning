import { useEffect, useState } from 'react'
import { fetchLists } from './api/listsApi'
import Header from './components/Header/Header'
import Board from './components/Board/Board'
import styles from './App.module.css'

export default function App() {
  const [lists, setLists] = useState([])
  const [error, setError] = useState(null)

  useEffect(() => {
    fetchLists()
      .then(setLists)
      .catch(() => setError('データの取得に失敗しました'))
  }, [])

  return (
    <div className={styles.app}>
      <Header />
      {error ? (
        <p className={styles.error}>{error}</p>
      ) : (
        <Board lists={lists} />
      )}
    </div>
  )
}
