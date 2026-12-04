import { describe, expect, it } from 'vitest'
import { toPersonRequest, validatePerson } from './validation'

describe('person form validation', () => {
  it('requires fullName', () => {
    expect(validatePerson({ fullName: '' })).toEqual({
      fullName: 'Vui lòng nhập họ tên.',
    })
  })

  it('rejects a fullName longer than 255 characters', () => {
    expect(validatePerson({ fullName: 'A'.repeat(256) })).toEqual({
      fullName: 'Họ tên tối đa 255 ký tự.',
    })
  })

  it('accepts a fullName within 255 characters', () => {
    expect(validatePerson({ fullName: 'A'.repeat(255) })).toEqual({})
  })

  it('rejects a nationalId that is not exactly 12 digits', () => {
    expect(validatePerson({ fullName: 'Nguyen Van A', nationalId: '123' })).toEqual({
      nationalId: 'Số CCCD phải gồm đúng 12 chữ số.',
    })
    expect(validatePerson({ fullName: 'Nguyen Van A', nationalId: 'abcd12345678' })).toEqual({
      nationalId: 'Số CCCD phải gồm đúng 12 chữ số.',
    })
    expect(validatePerson({ fullName: 'Nguyen Van A', nationalId: '1234567890123' })).toEqual({
      nationalId: 'Số CCCD phải gồm đúng 12 chữ số.',
    })
  })

  it('accepts a valid 12-digit nationalId', () => {
    expect(validatePerson({ fullName: 'Nguyen Van A', nationalId: '001092001234' })).toEqual({})
  })

  it('allows a null or empty nationalId', () => {
    expect(validatePerson({ fullName: 'Nguyen Van A', nationalId: null })).toEqual({})
    expect(validatePerson({ fullName: 'Nguyen Van A', nationalId: '' })).toEqual({})
  })

  it('rejects an invalid email', () => {
    expect(validatePerson({ fullName: 'Nguyen Van A', email: 'not-an-email' })).toEqual({
      email: 'Email không hợp lệ.',
    })
  })

  it('accepts a valid email', () => {
    expect(validatePerson({ fullName: 'Nguyen Van A', email: 'a@example.com' })).toEqual({})
  })

  it('accepts an email whose domain has no dot, matching the backend @Email rule', () => {
    expect(validatePerson({ fullName: 'Nguyen Van A', email: 'a@localhost' })).toEqual({})
  })

  it('rejects a phone longer than 32 characters', () => {
    expect(validatePerson({ fullName: 'Nguyen Van A', phone: '1'.repeat(33) })).toEqual({
      phone: 'Số điện thoại tối đa 32 ký tự.',
    })
  })

  it('accepts a phone within 32 characters', () => {
    expect(validatePerson({ fullName: 'Nguyen Van A', phone: '0912345678' })).toEqual({})
  })

  it('trims and maps values correctly with toPersonRequest', () => {
    expect(
      toPersonRequest({
        fullName: '  Nguyen Van A  ',
        gender: 'MALE',
        phone: ' 0912345678 ',
        email: ' a@example.com ',
        nationalId: ' 001092001234 ',
      }),
    ).toEqual({
      fullName: 'Nguyen Van A',
      gender: 'MALE',
      phone: '0912345678',
      email: 'a@example.com',
      nationalId: '001092001234',
    })
  })

  it('converts empty optional fields to null in toPersonRequest', () => {
    expect(toPersonRequest({ fullName: 'Nguyen Van A' })).toEqual({
      fullName: 'Nguyen Van A',
      gender: null,
      phone: null,
      email: null,
      nationalId: null,
    })
  })
})
