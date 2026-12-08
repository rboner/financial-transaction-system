import dayjs from 'dayjs'
import { DatePicker } from '@mui/x-date-pickers/DatePicker'

interface DateFilterProps {
  label: string
  value: string
  onChange: (isoDate: string) => void
  minDate?: string
  maxDate?: string
}

/** A date picker that speaks ISO calendar dates (`2026-12-09`), the format the API expects. */
export function DateFilter({ label, value, onChange, minDate, maxDate }: DateFilterProps) {
  return (
    <DatePicker
      label={label}
      value={value ? dayjs(value) : null}
      minDate={minDate ? dayjs(minDate) : undefined}
      maxDate={maxDate ? dayjs(maxDate) : undefined}
      onChange={(date) => onChange(date && date.isValid() ? date.format('YYYY-MM-DD') : '')}
      slotProps={{ textField: { size: 'small', fullWidth: true }, field: { clearable: true } }}
    />
  )
}
