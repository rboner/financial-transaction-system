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

const EARLIEST_YEAR = 1900

/** Half-typed years such as 0202 parse as valid dates; out-of-range dates still go through so the field and filter agree. */
const isComplete = (date: Dayjs) => date.isValid() && date.year() >= EARLIEST_YEAR

/**
 * A date picker that speaks ISO calendar dates (`2026-12-09`), the format the API expects. Only a cleared field or
 * a complete date reaches the caller.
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
      onChange={(date) => {
        setDraft(date)
        if (!date) onChange('')
        else if (isComplete(date)) onChange(date.format('YYYY-MM-DD'))
      }}
      slotProps={{ textField: { size: 'small', fullWidth: true }, field: { clearable: true } }}
    />
  )
}
