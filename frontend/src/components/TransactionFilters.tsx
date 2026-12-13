import { Box, MenuItem, TextField } from '@mui/material'
import { useTranslation } from 'react-i18next'
import type { HistoryFilters } from '../api/endpoints'
import { parseAmount } from '../lib/amount'
import { amountRangeInverted } from '../lib/transactionFilters'
import { DateFilter } from './DateFilter'

const SHOW_EMPTY_OPTION = { select: { displayEmpty: true }, inputLabel: { shrink: true } }

const SORT_OPTIONS = [
  { value: 'createdAt:DESC', labelKey: 'filters.sort.newestFirst' },
  { value: 'createdAt:ASC', labelKey: 'filters.sort.oldestFirst' },
  { value: 'amount:DESC', labelKey: 'filters.sort.amountHighToLow' },
  { value: 'amount:ASC', labelKey: 'filters.sort.amountLowToHigh' },
] as const

interface TransactionFiltersProps {
  filters: HistoryFilters
  onChange: (filters: HistoryFilters) => void
  /** The wide admin table fits all seven filters in one row; the 960px customer column takes two. */
  wide?: boolean
}

export function TransactionFilters({ filters, onChange, wide = false }: TransactionFiltersProps) {
  const { t } = useTranslation(['transactions', 'common'])
  const set = <K extends keyof HistoryFilters>(key: K, value: HistoryFilters[K]) => onChange({ ...filters, [key]: value, page: 0 })
  const amountRangeInvalid = amountRangeInverted(filters)

  return (
    <Box
      sx={{
        display: 'grid',
        gridTemplateColumns: { xs: 'repeat(2, minmax(0, 1fr))', sm: 'repeat(4, minmax(0, 1fr))', lg: wide ? 'repeat(7, minmax(0, 1fr))' : undefined },
        gap: 1.5,
        p: 2,
        bgcolor: 'background.highlighted1',
        borderBottom: 1,
        borderColor: 'divider',
      }}
    >
      <DateFilter label={t('common:fields.from')} value={filters.from ?? ''} maxDate={filters.to || undefined} onChange={(value) => set('from', value)} />
      <DateFilter label={t('common:fields.to')} value={filters.to ?? ''} minDate={filters.from || undefined} onChange={(value) => set('to', value)} />
      <TextField
        select
        size="small"
        label={t('filters.type')}
        value={filters.type}
        onChange={(e) => set('type', e.target.value as HistoryFilters['type'])}
        slotProps={SHOW_EMPTY_OPTION}
      >
        <MenuItem value="">{t('common:all')}</MenuItem>
        <MenuItem value="DEPOSIT">{t('common:transactionType.DEPOSIT')}</MenuItem>
        <MenuItem value="WITHDRAWAL">{t('common:transactionType.WITHDRAWAL')}</MenuItem>
        <MenuItem value="TRANSFER">{t('common:transactionType.TRANSFER')}</MenuItem>
      </TextField>
      <TextField
        select
        size="small"
        label={t('common:fields.status')}
        value={filters.status}
        onChange={(e) => set('status', e.target.value as HistoryFilters['status'])}
        slotProps={SHOW_EMPTY_OPTION}
      >
        <MenuItem value="">{t('common:all')}</MenuItem>
        <MenuItem value="SUCCESS">{t('common:transactionStatus.SUCCESS')}</MenuItem>
        <MenuItem value="FAILED">{t('common:transactionStatus.FAILED')}</MenuItem>
        <MenuItem value="PENDING">{t('common:transactionStatus.PENDING')}</MenuItem>
      </TextField>
      <TextField
        size="small"
        label={t('filters.minAmount')}
        value={filters.minAmount}
        onChange={(e) => set('minAmount', e.target.value)}
        error={(Boolean(filters.minAmount) && !parseAmount(filters.minAmount!)) || amountRangeInvalid}
        slotProps={{ htmlInput: { inputMode: 'decimal' } }}
      />
      <TextField
        size="small"
        label={t('filters.maxAmount')}
        value={filters.maxAmount}
        onChange={(e) => set('maxAmount', e.target.value)}
        error={(Boolean(filters.maxAmount) && !parseAmount(filters.maxAmount!)) || amountRangeInvalid}
        slotProps={{ htmlInput: { inputMode: 'decimal' } }}
      />
      <TextField
        select
        size="small"
        label={t('filters.sortBy')}
        value={`${filters.sort}:${filters.direction}`}
        sx={{ gridColumn: { xs: '1 / -1', sm: 'span 2', lg: wide ? 'span 1' : undefined } }}
        onChange={(e) => {
          const [sort, direction] = e.target.value.split(':') as [HistoryFilters['sort'], HistoryFilters['direction']]
          onChange({ ...filters, sort, direction, page: 0 })
        }}
      >
        {SORT_OPTIONS.map((option) => (
          <MenuItem key={option.value} value={option.value}>
            {t(option.labelKey)}
          </MenuItem>
        ))}
      </TextField>
    </Box>
  )
}
