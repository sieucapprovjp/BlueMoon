import { describe, expect, it } from 'vitest'
import { toApartmentRequest, validateApartment } from './validation'

describe('apartment form validation', () => {
  it('requires every contract field', () => {
    expect(validateApartment({ code: '' })).toEqual({
      code: 'Vui lòng nhập mã căn hộ.',
      floor: 'Vui lòng nhập tầng.',
      areaSquareMeters: 'Vui lòng nhập diện tích.',
    })
  })

  it('rejects a code longer than 32 characters', () => {
    expect(validateApartment({ code: 'A'.repeat(33), floor: 1, areaSquareMeters: 50 })).toEqual({
      code: 'Mã căn hộ tối đa 32 ký tự.',
    })
  })

  it('keeps the floor inside 1..30', () => {
    expect(validateApartment({ code: 'A101', floor: 0, areaSquareMeters: 50 })).toEqual({
      floor: 'Tầng phải là số nguyên từ 1 đến 30.',
    })
    expect(validateApartment({ code: 'A101', floor: 31, areaSquareMeters: 50 })).toEqual({
      floor: 'Tầng phải là số nguyên từ 1 đến 30.',
    })
    expect(validateApartment({ code: 'A101', floor: 2.5, areaSquareMeters: 50 })).toEqual({
      floor: 'Tầng phải là số nguyên từ 1 đến 30.',
    })
    expect(validateApartment({ code: 'A101', floor: 30, areaSquareMeters: 50 })).toEqual({})
  })

  it('requires a positive area', () => {
    expect(validateApartment({ code: 'A101', floor: 1, areaSquareMeters: 0 })).toEqual({
      areaSquareMeters: 'Diện tích phải lớn hơn 0.',
    })
  })

  it('trims the code before submitting', () => {
    expect(toApartmentRequest({ code: '  a101 ', floor: 4, areaSquareMeters: 75.5 })).toEqual({
      code: 'a101',
      floor: 4,
      areaSquareMeters: 75.5,
    })
  })
})
