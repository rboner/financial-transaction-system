import { TablePagination } from '@mui/material'
import { useTranslation } from 'react-i18next'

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
  const { t } = useTranslation()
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
      labelRowsPerPage={t('pagination.rowsPerPage')}
      labelDisplayedRows={({ from, to, count }) => t('pagination.displayedRows', { from, to, total: count })}
      getItemAriaLabel={(type) => t(`pagination.${type}`)}
    />
  )
}
