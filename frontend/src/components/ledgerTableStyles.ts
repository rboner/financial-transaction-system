import type { SxProps, Theme } from '@mui/material'

/** Shared styling of the passbook tables: money out reads in the error tone, money in in the success tone. */
export const LEDGER_TABLE_SX = {
  '& thead th': {
    bgcolor: 'background.highlighted1',
    color: 'text.secondary',
    fontWeight: 'medium',
    whiteSpace: 'nowrap',
    borderBottom: 2,
    borderBottomColor: 'dividerStrong',
  },
  '& tbody tr.failed td': { color: 'text.disabled' },
  '& tbody tr.failed td.amount': { textDecoration: 'line-through' },
} satisfies SxProps<Theme>

export const AMOUNT_CELL_SX = { textAlign: 'right', whiteSpace: 'nowrap', fontWeight: 'medium' } satisfies SxProps<Theme>
export const DEBIT_CELL_SX = { ...AMOUNT_CELL_SX, color: 'error.text', borderLeft: 1, borderLeftColor: 'divider' } satisfies SxProps<Theme>
export const CREDIT_CELL_SX = { ...AMOUNT_CELL_SX, color: 'success.text' } satisfies SxProps<Theme>
export const LEDGER_RULE_SX = { borderLeft: 1, borderLeftColor: 'divider' } satisfies SxProps<Theme>
export const BALANCE_CELL_SX = { ...AMOUNT_CELL_SX, ...LEDGER_RULE_SX } satisfies SxProps<Theme>
export const CARRY_ROW_SX = { '& td': { bgcolor: 'background.highlighted1', fontWeight: 'medium' } } satisfies SxProps<Theme>
export const CLICKABLE_ROW_SX = { cursor: 'pointer' } satisfies SxProps<Theme>
