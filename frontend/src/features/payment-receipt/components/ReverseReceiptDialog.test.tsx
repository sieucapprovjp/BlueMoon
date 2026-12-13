import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { ReverseReceiptDialog } from './ReverseReceiptDialog'

describe('ReverseReceiptDialog', () => {
  it('requires a reason before the reversal can be confirmed', async () => {
    const onReverse = vi.fn().mockResolvedValue(undefined)
    render(<ReverseReceiptDialog receiptNumber="PAY-0001" onReverse={onReverse} />)

    await userEvent.click(screen.getByRole('button', { name: 'Hoàn tác phiếu PAY-0001' }))
    const confirm = await screen.findByRole('button', { name: 'Hoàn tác phiếu' })
    expect(confirm).toBeDisabled()

    await userEvent.click(screen.getByLabelText('Lý do hoàn tác'))
    await userEvent.paste('  Nhập sai căn hộ  ')
    expect(confirm).toBeEnabled()
    await userEvent.click(confirm)

    expect(onReverse).toHaveBeenCalledWith('Nhập sai căn hộ')
  })
})
