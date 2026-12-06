import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import CardModal from './CardModal'

const card = { id: 1, title: 'カードA', memo: 'メモA', dueDate: '2026-12-31', completed: false, position: 0, listId: 1 }

const setup = () => render(<CardModal card={card} onSave={vi.fn()} onDelete={vi.fn()} onClose={vi.fn()} />)

describe('CardModal のラベルと入力欄の関連付け', () => {
  it('ラベル文字から入力欄を引ける（タイトル・期限日・メモ）', () => {
    setup()
    expect(screen.getByLabelText('タイトル')).toHaveValue('カードA')
    expect(screen.getByLabelText('期限日')).toHaveValue('2026-12-31')
    expect(screen.getByLabelText('メモ')).toHaveValue('メモA')
  })

  it('ラベル文字をクリックすると対応する入力欄にフォーカスが当たる', async () => {
    const user = userEvent.setup()
    setup()

    await user.click(screen.getByText('メモ'))
    expect(screen.getByLabelText('メモ')).toHaveFocus()

    await user.click(screen.getByText('期限日'))
    expect(screen.getByLabelText('期限日')).toHaveFocus()
  })
})
