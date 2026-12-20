import { render, screen } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import Card from './Card'

// 期限の色は「利用者の暦の日付」で決まる。UTC の CI でも日本時間で確かめる(#93)
beforeEach(() => {
  vi.stubEnv('TZ', 'Asia/Tokyo')
  vi.useFakeTimers()
})

afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllEnvs()
})

function dueLabel(dueDate, completed = false) {
  render(
    <Card
      card={{ id: 1, title: 'テスト', dueDate, completed }}
      onDelete={() => {}}
      onOpen={() => {}}
      onToggleComplete={() => {}}
    />,
  )
  return screen.getByText(`📅 ${dueDate.replaceAll('-', '/')}`)
}

// 日付が変わった直後と直前の両方で、同じ結果になること
describe.each(['00:30', '23:30'])('期限の色(日本時間 2026-12-31 %s)', time => {
  beforeEach(() => {
    vi.setSystemTime(new Date(`2026-12-31T${time}:00+09:00`))
    expect(new Date().getTimezoneOffset()).toBe(-540)
  })

  it.each([
    ['昨日', '2026-12-30', 'overdue'],
    ['今日', '2026-12-31', 'dueSoon'],
    ['1日後', '2027-01-01', 'dueSoon'],
    ['2日後', '2027-01-02', 'dueSoon'],
    ['3日後', '2027-01-03', 'none'],
  ])('%s', (_, dueDate, expected) => {
    const { className } = dueLabel(dueDate)
    expect(className.includes('overdue')).toBe(expected === 'overdue')
    expect(className.includes('dueSoon')).toBe(expected === 'dueSoon')
  })

  it('完了済みには色を付けない', () => {
    const { className } = dueLabel('2026-12-30', true)
    expect(className).not.toMatch(/overdue|dueSoon/)
  })
})
