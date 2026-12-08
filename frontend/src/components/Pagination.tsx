import { TablePagination } from '@mui/material'

interface PaginationProps {
  page: number
  size: number
  totalElements: number
  onPageChange: (page: number) => void
  onSizeChange?: (size: number) => void
}

const PAGE_SIZES = [10, 20, 50, 100]

/** Server-side paging: the API returns one page, this only renders the controls. */
export function Pagination({ page, size, totalElements, onPageChange, onSizeChange }: PaginationProps) {
  if (totalElements === 0) return null
  return (
    <TablePagination
      component="div"
      count={totalElements}
      page={page}
      rowsPerPage={size}
      rowsPerPageOptions={onSizeChange ? PAGE_SIZES : [size]}
      onPageChange={(_, next) => onPageChange(next)}
      onRowsPerPageChange={(event) => onSizeChange?.(Number(event.target.value))}
      labelRowsPerPage="Sayfa başına"
      labelDisplayedRows={({ from, to, count }) => `${from}–${to} / ${count}`}
      getItemAriaLabel={(type) => (type === 'next' ? 'Sonraki sayfa' : type === 'previous' ? 'Önceki sayfa' : type)}
    />
  )
}
