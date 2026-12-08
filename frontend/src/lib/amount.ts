const THOUSANDS_WITH_DOTS = /^\d{1,3}(\.\d{3})+$/

/**
 * Turns what a person types into the API's decimal string: "1.250,50", "50.000", "1250.5" and "1 250" all work.
 * Turkish writes thousands with dots and decimals with a comma, so "1.250" is one thousand two hundred fifty.
 * Returns null when the input is not a positive amount with at most two decimals.
 */
export function parseAmount(input: string): string | null {
  let value = input.replace(/\s/g, '')
  if (value.includes(',')) {
    value = value.replace(/\./g, '').replace(',', '.')
  } else if (THOUSANDS_WITH_DOTS.test(value)) {
    value = value.replace(/\./g, '')
  }
  if (!/^\d+(\.\d{1,2})?$/.test(value)) return null
  const [whole, fraction = ''] = value.split('.')
  const normalized = `${whole.replace(/^0+(?=\d)/, '')}.${fraction.padEnd(2, '0')}`
  return normalized === '0.00' ? null : normalized
}
