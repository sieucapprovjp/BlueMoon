import { describe, expect, it } from 'vitest'
import { validateIssue, validateProfile } from './validation'

describe('account validation', () => {
  it('requires a well-formed email and a name to issue an account', () => {
    expect(validateIssue('', '', '')).toEqual({
      email: 'Vui lòng nhập email.',
      fullName: 'Vui lòng nhập họ tên.',
    })
    expect(validateIssue('not-an-email', 'A', '').email).toBe('Email không hợp lệ.')
    expect(validateIssue(' a@b.co ', 'A', '')).toEqual({})
  })

  it('limits name and phone lengths like the contract', () => {
    expect(validateIssue('a@b.co', 'x'.repeat(256), '').fullName).toBeDefined()
    expect(validateIssue('a@b.co', 'A', '1'.repeat(33)).phone).toBeDefined()
    expect(validateProfile('', '')).toEqual({ fullName: 'Vui lòng nhập họ tên.' })
    expect(validateProfile('A', '0900')).toEqual({})
  })
})
