import { act, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import Notifications from './Notifications'

describe('Notifications', () => {
  beforeEach(() => {
    vi.useFakeTimers()
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('通知が無いときは何も描画しない', () => {
    const { container } = render(<Notifications notices={[]} onDismiss={() => {}} />)
    expect(container).toBeEmptyDOMElement()
  })

  it('メッセージを role=alert で表示する', () => {
    render(<Notifications notices={[{ id: 1, message: '失敗しました' }]} onDismiss={() => {}} />)
    expect(screen.getByRole('alert')).toHaveTextContent('失敗しました')
  })

  it('6秒後に自動で閉じる', () => {
    const onDismiss = vi.fn()
    render(<Notifications notices={[{ id: 7, message: '失敗しました' }]} onDismiss={onDismiss} />)

    act(() => { vi.advanceTimersByTime(5999) })
    expect(onDismiss).not.toHaveBeenCalled()

    act(() => { vi.advanceTimersByTime(1) })
    expect(onDismiss).toHaveBeenCalledWith(7)
  })
})
