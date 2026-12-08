import { Box, MenuItem, TextField } from '@mui/material'
import type { HistoryFilters } from '../api/endpoints'
import { parseAmount } from '../lib/amount'
import { DateFilter } from './DateFilter'

const SHOW_EMPTY_OPTION = { select: { displayEmpty: true }, inputLabel: { shrink: true } }

const SORT_OPTIONS = [
  { value: 'createdAt:DESC', label: 'En yeni önce' },
  { value: 'createdAt:ASC', label: 'En eski önce' },
  { value: 'amount:DESC', label: 'Tutar, büyükten küçüğe' },
  { value: 'amount:ASC', label: 'Tutar, küçükten büyüğe' },
]

interface TransactionFiltersProps {
  filters: HistoryFilters
  onChange: (filters: HistoryFilters) => void
}

export function TransactionFilters({ filters, onChange }: TransactionFiltersProps) {
  const set = <K extends keyof HistoryFilters>(key: K, value: HistoryFilters[K]) => onChange({ ...filters, [key]: value, page: 0 })

  return (
    <Box
      sx={{
        display: 'grid',
        gridTemplateColumns: 'repeat(auto-fit, minmax(140px, 1fr))',
        gap: 1.5,
        p: 2,
        bgcolor: 'background.highlighted1',
        borderBottom: 1,
        borderColor: 'divider',
      }}
    >
      <DateFilter label="Başlangıç" value={filters.from ?? ''} maxDate={filters.to || undefined} onChange={(value) => set('from', value)} />
      <DateFilter label="Bitiş" value={filters.to ?? ''} minDate={filters.from || undefined} onChange={(value) => set('to', value)} />
      <TextField
        select
        size="small"
        label="İşlem türü"
        value={filters.type}
        onChange={(e) => set('type', e.target.value as HistoryFilters['type'])}
        slotProps={SHOW_EMPTY_OPTION}
      >
        <MenuItem value="">Tümü</MenuItem>
        <MenuItem value="DEPOSIT">Para yatırma</MenuItem>
        <MenuItem value="WITHDRAWAL">Para çekme</MenuItem>
        <MenuItem value="TRANSFER">Transfer</MenuItem>
      </TextField>
      <TextField
        select
        size="small"
        label="Durum"
        value={filters.status}
        onChange={(e) => set('status', e.target.value as HistoryFilters['status'])}
        slotProps={SHOW_EMPTY_OPTION}
      >
        <MenuItem value="">Tümü</MenuItem>
        <MenuItem value="SUCCESS">Başarılı</MenuItem>
        <MenuItem value="FAILED">Başarısız</MenuItem>
        <MenuItem value="PENDING">Beklemede</MenuItem>
      </TextField>
      <TextField
        size="small"
        label="En az tutar"
        value={filters.minAmount}
        onChange={(e) => set('minAmount', e.target.value)}
        error={Boolean(filters.minAmount) && !parseAmount(filters.minAmount!)}
        slotProps={{ htmlInput: { inputMode: 'decimal' } }}
      />
      <TextField
        size="small"
        label="En çok tutar"
        value={filters.maxAmount}
        onChange={(e) => set('maxAmount', e.target.value)}
        error={Boolean(filters.maxAmount) && !parseAmount(filters.maxAmount!)}
        slotProps={{ htmlInput: { inputMode: 'decimal' } }}
      />
      <TextField
        select
        size="small"
        label="Sıralama"
        value={`${filters.sort}:${filters.direction}`}
        onChange={(e) => {
          const [sort, direction] = e.target.value.split(':') as [HistoryFilters['sort'], HistoryFilters['direction']]
          onChange({ ...filters, sort, direction, page: 0 })
        }}
      >
        {SORT_OPTIONS.map((option) => (
          <MenuItem key={option.value} value={option.value}>
            {option.label}
          </MenuItem>
        ))}
      </TextField>
    </Box>
  )
}
