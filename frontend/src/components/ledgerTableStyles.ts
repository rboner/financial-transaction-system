import type { SxProps, Theme } from '@mui/material'
import { FONTS } from '../theme/constants'

/**
 * The Mizan ledger table: ruled rows, no zebra. Failed attempts are muted, never struck through; their chip and
 * reason explain them.
 */
export const LEDGER_TABLE_SX = {
  '& thead th': { color: 'text.secondary' },
  '& tbody td': { borderBottomColor: 'divider' },
  '& tbody tr.failed td': { color: 'text.disabled' },
  '& tbody tr.failed td.amount': { color: 'text.disabled' },
} satisfies SxProps<Theme>

export const MONO_SX = { fontFamily: FONTS.mono, fontSize: 13, lineHeight: '20px' } satisfies SxProps<Theme>

export const AMOUNT_CELL_SX = { textAlign: 'right', whiteSpace: 'nowrap', fontWeight: 600 } satisfies SxProps<Theme>

/** The denge ekseni: a 2px ochre rule between the out and in columns. */
const AXIS_SX = { borderRight: 2, borderRightColor: 'ledger.axis' } satisfies SxProps<Theme>
export const DEBIT_CELL_SX = { ...AMOUNT_CELL_SX, ...AXIS_SX, color: 'text.primary' } satisfies SxProps<Theme>
export const CREDIT_CELL_SX = { ...AMOUNT_CELL_SX, color: 'success.text' } satisfies SxProps<Theme>
export const BALANCE_CELL_SX = { ...AMOUNT_CELL_SX } satisfies SxProps<Theme>
export const CARRY_ROW_SX = { '& td': { bgcolor: 'background.highlighted1', fontWeight: 600 } } satisfies SxProps<Theme>
export const TOTAL_ROW_SX = { '& td': { borderTop: 1, borderTopColor: 'text.primary', fontWeight: 700 } } satisfies SxProps<Theme>
/** The double rule under every total and under the main balance figure. */
export const DOUBLE_RULE_SX = { borderBottom: '3px double', borderBottomColor: 'text.primary', display: 'inline-block' } satisfies SxProps<Theme>
export const CLICKABLE_ROW_SX = { cursor: 'pointer' } satisfies SxProps<Theme>
