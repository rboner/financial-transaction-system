import type { HistoryFilters } from '../api/endpoints'
import { parseAmount } from './amount'

export const INITIAL_FILTERS: HistoryFilters = {
  from: '', to: '', type: '', status: '', minAmount: '', maxAmount: '',
  page: 0, size: 20, sort: 'createdAt', direction: 'DESC',
}

/** The typed amounts ("1.250,50") become API decimals; anything unparseable is left out of the query. */
export function toQuery(filters: HistoryFilters): HistoryFilters {
  return {
    ...filters,
    minAmount: filters.minAmount ? parseAmount(filters.minAmount) ?? undefined : undefined,
    maxAmount: filters.maxAmount ? parseAmount(filters.maxAmount) ?? undefined : undefined,
  }
}

export function amountRangeInverted(filters: HistoryFilters): boolean {
  const min = filters.minAmount ? parseAmount(filters.minAmount) : null
  const max = filters.maxAmount ? parseAmount(filters.maxAmount) : null
  return min !== null && max !== null && Number(min) > Number(max)
}

export function isFiltered(filters: HistoryFilters): boolean {
  const { page: _page, size: _size, ...rest } = filters
  const { page: _p, size: _s, ...initial } = INITIAL_FILTERS
  return JSON.stringify(rest) !== JSON.stringify(initial)
}
