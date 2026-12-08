interface PaginationProps {
  page: number
  totalPages: number
  totalElements: number
  onChange: (page: number) => void
}

export function Pagination({ page, totalPages, totalElements, onChange }: PaginationProps) {
  if (totalElements === 0) return null
  return (
    <div className="pagination">
      <span>
        {totalElements} kayıt, sayfa {page + 1} / {Math.max(totalPages, 1)}
      </span>
      <div className="button-row">
        <button type="button" className="button secondary small" disabled={page === 0} onClick={() => onChange(page - 1)}>
          Önceki
        </button>
        <button
          type="button"
          className="button secondary small"
          disabled={page + 1 >= totalPages}
          onClick={() => onChange(page + 1)}
        >
          Sonraki
        </button>
      </div>
    </div>
  )
}
