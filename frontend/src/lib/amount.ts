import { currentLocale } from '../i18n'

function separatorsOf(locale: string) {
  const parts = new Intl.NumberFormat(locale).formatToParts(12345.6)
  return {
    group: parts.find((part) => part.type === 'group')?.value ?? ',',
    decimal: parts.find((part) => part.type === 'decimal')?.value ?? '.',
  }
}

const escape = (text: string) => text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')

/**
 * Turns what a person types into the API's decimal string, using the separators of their language.
 * In Turkish and Spanish "1.250,50" and "50.000" work, in English "1,250.50" and "50,000". A lone group separator
 * that cannot be thousands, as in Turkish "1250.5" or English "1250,5", is read as the decimal point.
 * Returns null when the input is not a positive amount with at most two decimals.
 */
export function parseAmount(input: string, locale: string = currentLocale()): string | null {
  const { group, decimal } = separatorsOf(locale)
  let value = input.replace(/\s/g, '')
  if (value.includes(decimal)) {
    value = value.split(group).join('').replace(decimal, '.')
  } else if (new RegExp(`^\\d{1,3}(${escape(group)}\\d{3})+$`).test(value)) {
    value = value.split(group).join('')
  } else {
    value = value.replace(group, '.')
  }
  if (!/^\d+(\.\d{1,2})?$/.test(value)) return null
  const [whole, fraction = ''] = value.split('.')
  const normalized = `${whole.replace(/^0+(?=\d)/, '')}.${fraction.padEnd(2, '0')}`
  return normalized === '0.00' ? null : normalized
}
