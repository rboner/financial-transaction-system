import { useState } from 'react'
import dayjs, { type Dayjs } from 'dayjs'
import { DatePicker } from '@mui/x-date-pickers/DatePicker'

interface DateFilterProps {
  label: string
  value: string
  onChange: (isoDate: string) => void
  minDate?: string
  maxDate?: string
}

const toDayjs = (isoDate: string) => (isoDate ? dayjs(isoDate) : null)

/**
 * A date picker that speaks ISO calendar dates (`2026-12-09`), the format the API expects. Only a cleared field or
 * a date the picker accepts reaches the caller, so half-typed years such as 0202 never become a filter.
 */
export function DateFilter({ label, value, onChange, minDate, maxDate }: DateFilterProps) {
  const [draft, setDraft] = useState<Dayjs | null>(() => toDayjs(value))
  const [appliedValue, setAppliedValue] = useState(value)
  if (value !== appliedValue) {
    setAppliedValue(value)
    setDraft(toDayjs(value))
  }

  return (
    <DatePicker
      label={label}
      value={draft}
      minDate={minDate ? dayjs(minDate) : undefined}
      maxDate={maxDate ? dayjs(maxDate) : undefined}
      onChange={(date, { validationError }) => {
        setDraft(date)
        if (!validationError) onChange(date ? date.format('YYYY-MM-DD') : '')
      }}
      slotProps={{ textField: { size: 'small', fullWidth: true }, field: { clearable: true } }}
    />
  )
}
