import { describe, expect, it } from 'vitest'
import { parseAmount } from './amount'

describe('parseAmount', () => {
  describe.each(['tr-TR', 'es-ES'])('with dot thousands and a decimal comma (%s)', (locale) => {
    it.each([
      ['1.250,50', '1250.50'],
      ['50.000', '50000.00'],
      ['1.000.000', '1000000.00'],
      ['1250.5', '1250.50'],
      ['1250,5', '1250.50'],
      ['1 250', '1250.00'],
      ['0,01', '0.01'],
      ['007', '7.00'],
    ])('reads %s as %s', (input, expected) => {
      expect(parseAmount(input, locale)).toBe(expected)
    })

    it.each(['', '0', '0,00', '-5', '10,005', '12.3456', 'abc', '1,2,3'])('rejects %s', (input) => {
      expect(parseAmount(input, locale)).toBeNull()
    })
  })

  describe('with comma thousands and a decimal point (en-US)', () => {
    it.each([
      ['1,250.50', '1250.50'],
      ['50,000', '50000.00'],
      ['1,000,000', '1000000.00'],
      ['1250,5', '1250.50'],
      ['1250.5', '1250.50'],
      ['1 250', '1250.00'],
      ['0.01', '0.01'],
    ])('reads %s as %s', (input, expected) => {
      expect(parseAmount(input, 'en-US')).toBe(expected)
    })

    it.each(['', '0', '0.00', '-5', '10.005', '12,3456', 'abc', '1.2.3'])('rejects %s', (input) => {
      expect(parseAmount(input, 'en-US')).toBeNull()
    })
  })
})
