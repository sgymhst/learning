import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import ConfirmDialog from './ConfirmDialog'

const setup = () => {
  const onConfirm = vi.fn()
  const onCancel = vi.fn()
  render(<ConfirmDialog message="削除しますか？" onConfirm={onConfirm} onCancel={onCancel} />)
  return { onConfirm, onCancel }
}

describe('ConfirmDialog', () => {
  it('Escape で閉じる（onCancel が呼ばれ、onConfirm は呼ばれない）', async () => {
    const user = userEvent.setup()
    const { onConfirm, onCancel } = setup()

    await user.keyboard('{Escape}')

    expect(onCancel).toHaveBeenCalledTimes(1)
    expect(onConfirm).not.toHaveBeenCalled()
  })

  it('開いた直後のフォーカスは破壊的でない「キャンセル」にある', () => {
    setup()
    expect(screen.getByRole('button', { name: 'キャンセル' })).toHaveFocus()
  })

  it('開いた直後に Enter を押しても削除は実行されない', async () => {
    const user = userEvent.setup()
    const { onConfirm, onCancel } = setup()

    await user.keyboard('{Enter}')

    expect(onConfirm).not.toHaveBeenCalled()
    expect(onCancel).toHaveBeenCalledTimes(1)
  })

  it('Escape 以外のキーでは閉じない', async () => {
    const user = userEvent.setup()
    const { onCancel } = setup()

    await user.keyboard('a')

    expect(onCancel).not.toHaveBeenCalled()
  })
})
