/**
 * Turns what a person types ("1.250,50", "1250.5", "1 250") into the API's decimal string ("1250.50").
 * Returns null when the input is not a positive amount with at most two decimals.
 */
export function parseAmount(input: string): string | null {
  let value = input.replace(/\s/g, '')
  if (value.includes(',')) {
    value = value.replace(/\./g, '').replace(',', '.')
  }
  if (!/^\d+(\.\d{1,2})?$/.test(value)) return null
  const [whole, fraction = ''] = value.split('.')
  const normalized = `${whole.replace(/^0+(?=\d)/, '')}.${fraction.padEnd(2, '0')}`
  return normalized === '0.00' ? null : normalized
}
