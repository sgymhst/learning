import { useEffect, useRef, useState } from 'react'
import { searchCards } from '../../api/cardsApi'
import styles from './Header.module.css'

export default function Header({ lists, onOpenCard, onError }) {
  const [query, setQuery] = useState('')
  const [results, setResults] = useState([])
  const [isOpen, setIsOpen] = useState(false)
  const timerRef = useRef(null)
  const wrapperRef = useRef(null)

  // デバウンス検索
  useEffect(() => {
    if (!query.trim()) {
      setResults([])
      setIsOpen(false)
      return
    }
    clearTimeout(timerRef.current)
    timerRef.current = setTimeout(async () => {
      try {
        const data = await searchCards(query.trim())
        setResults(data)
        setIsOpen(true)
      } catch {
        setResults([])
        setIsOpen(false)
        // 「該当なし」と区別がつかなくなるため、失敗は黙って捨てずに通知する
        onError('カードの検索に失敗しました')
      }
    }, 300)
    return () => clearTimeout(timerRef.current)
  }, [query, onError])

  // 外側クリックで閉じる
  useEffect(() => {
    const handler = (e) => {
      if (wrapperRef.current && !wrapperRef.current.contains(e.target)) {
        setIsOpen(false)
      }
    }
    document.addEventListener('mousedown', handler)
    return () => document.removeEventListener('mousedown', handler)
  }, [])

  const handleSelect = (card) => {
    onOpenCard(card)
    setQuery('')
    setIsOpen(false)
  }

  // カードが属するリスト名を引く
  const getListTitle = (listId) => {
    const list = lists.find(l => l.id === listId)
    return list ? list.title : ''
  }

  return (
    <header className={styles.header}>
      <span className={styles.logo}>Trello Clone</span>
      <div className={styles.searchWrapper} ref={wrapperRef}>
        <input
          className={styles.searchInput}
          type="text"
          placeholder="カードを検索..."
          value={query}
          onChange={e => setQuery(e.target.value)}
          onFocus={() => results.length > 0 && setIsOpen(true)}
        />
        {isOpen && (
          <div className={styles.dropdown}>
            {results.length === 0 ? (
              <p className={styles.noResult}>該当するカードがありません</p>
            ) : (
              results.map(card => (
                <button
                  key={card.id}
                  className={styles.resultItem}
                  onClick={() => handleSelect(card)}
                >
                  <span className={styles.cardTitle}>{card.title}</span>
                  <span className={styles.listName}>{getListTitle(card.listId)}</span>
                </button>
              ))
            )}
          </div>
        )}
      </div>
    </header>
  )
}
