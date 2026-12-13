import { afterAll, describe, expect, it } from 'vitest'
import { i18n } from '../i18n'
import { formatDate, formatInstantDate, formatMoneyIn, formatMoneyOut } from './format'

describe('formatInstantDate', () => {
  it.each([
    ['2026-12-08T20:59:59Z', '2026-12-08'],
    ['2026-12-08T21:00:00Z', '2026-12-09'],
    ['2026-12-08T22:30:00.120Z', '2026-12-09'],
  ])('puts %s on the Istanbul day %s', (instant, istanbulDay) => {
    expect(formatInstantDate(instant)).toBe(formatDate(istanbulDay))
  })
})

describe.each([
  ['tr', 'TRY', '₺1.234,00', '₺0,00'],
  ['en', 'EUR', '€1,234.00', '€0.00'],
  ['es', 'EUR', '1234,00\u00a0€', '0,00\u00a0€'],
] as const)('signed money in %s', (language, currency, plain, zero) => {
  afterAll(() => i18n.changeLanguage('tr'))

  it('puts a true minus before money out and a plus before money in', async () => {
    await i18n.changeLanguage(language)
    expect(formatMoneyOut('1234.00', currency)).toBe(`\u2212${plain}`)
    expect(formatMoneyIn('1234.00', currency)).toBe(`+${plain}`)
  })

  it.each(['0.00', '0', '-0.00'])('leaves the zero amount %s unsigned', async (amount) => {
    await i18n.changeLanguage(language)
    expect(formatMoneyOut(amount, currency)).toBe(zero)
    expect(formatMoneyIn(amount, currency)).toBe(zero)
  })
})
