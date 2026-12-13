import { describe, expect, it } from 'vitest'
import { isPasswordValid, validateActivation, validateLogin } from './validation'

describe('auth validation', () => {
  it('mirrors the ADR-012 password policy', () => {
    expect(isPasswordValid('Abcdefg1')).toBe(true)
    expect(isPasswordValid('Abcdef1')).toBe(false)
    expect(isPasswordValid('abcdefg1')).toBe(false)
    expect(isPasswordValid('ABCDEFG1')).toBe(false)
    expect(isPasswordValid('Abcdefgh')).toBe(false)
  })

  it('requires email and password to sign in', () => {
    expect(validateLogin('', '')).toEqual({
      email: 'Vui lòng nhập email.',
      password: 'Vui lòng nhập mật khẩu.',
    })
    expect(validateLogin('a@b.co', 'x')).toEqual({})
  })

  it('requires a matching policy-compliant password to activate', () => {
    expect(validateActivation('Abcdefg1', 'Abcdefg1')).toEqual({})
    expect(validateActivation('weak', 'weak').newPassword).toBeDefined()
    expect(validateActivation('Abcdefg1', 'Different1').confirmPassword).toBeDefined()
  })
})
