import { useEffect, useRef, useState } from 'react'
import { searchCards } from '../../api/cardsApi'
import styles from './Header.module.css'

export default function Header({ lists, onOpenCard, onError }) {
  const [query, setQuery] = useState('')
  const [results, setResults] = useState([])
  const [isOpen, setIsOpen] = useState(false)
  // 入力してから、いま表示すべき検索の応答が返る（または失敗する）までの間 true
  const [isLoading, setIsLoading] = useState(false)
  const wrapperRef = useRef(null)

  // デバウンス検索
  useEffect(() => {
    // 空のときは検索しない。結果のクリアは入力時（handleChange）に行う
    // （effect 内で同期的に setState すると、余分な再レンダリングが起きる）
    if (!query.trim()) return
    // 入力が変わる（空にする・選択して消える場合も含む）か、アンマウントされたら true になる。
    // タイマーを止めるだけでは送信済みのリクエストは止まらず、遅れて届いた古い応答が
    // 新しい入力の結果を上書きしたり、空の入力欄でドロップダウンを開いたりする（#75）
    let stale = false
    const timer = setTimeout(async () => {
      try {
        const data = await searchCards(query.trim())
        // 古い応答では isLoading を触らない。新しい入力の検索はまだ続いているため
        if (stale) return
        setResults(data)
        setIsLoading(false)
        setIsOpen(true)
      } catch {
        // 古いクエリの失敗は、いまの入力とは関係がないので通知しない
        if (stale) return
        setResults([])
        setIsLoading(false)
        setIsOpen(false)
        // 「該当なし」と区別がつかなくなるため、失敗は黙って捨てずに通知する
        onError('カードの検索に失敗しました')
      }
    }, 300)
    return () => {
      stale = true
      clearTimeout(timer)
    }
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

  const handleChange = (e) => {
    const value = e.target.value
    setQuery(value)
    if (!value.trim()) {
      // 空にしたら前回の結果を残さない（打ち直したときに古い結果が一瞬出るのを防ぐ）。
      // 検索も行われないので、検索中の表示も消す
      setResults([])
      setIsLoading(false)
      setIsOpen(false)
    } else {
      // デバウンス中（300ms）と通信中を区別せず、入力した時点から応答が返るまで「検索中」を出す。
      // 前回の結果は、新しい検索が返るまで見せない
      setIsLoading(true)
      setIsOpen(true)
    }
  }

  const handleSelect = (card) => {
    onOpenCard(card)
    setQuery('')
    setResults([])
    setIsLoading(false)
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
          onChange={handleChange}
          onFocus={() => results.length > 0 && setIsOpen(true)}
        />
        {isOpen && (
          <div className={styles.dropdown}>
            {isLoading ? (
              <output className={styles.loading}>検索中...</output>
            ) : results.length === 0 ? (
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
