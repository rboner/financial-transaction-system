import type { CSSProperties } from 'react'
import type { TagColor, TagHue } from './tokens'

/** The ledger devices of the Mizan identity. */
export interface LedgerColors {
  axis: string
  ink: string
  tertiary: string
  chartOut: string
  focus: string
}

type MizanVariant = 'kpi' | 'amountLarge' | 'amount' | 'monoId' | 'wordmark' | 'wordmarkLarge'

declare module '@mui/material/styles' {
  interface TypographyVariants extends Record<MizanVariant, CSSProperties> {}
  interface TypographyVariantsOptions extends Partial<Record<MizanVariant, CSSProperties>> {}
  /** Every semantic slot carries `text`: the variant of its hue that is readable as text on a surface. */
  interface PaletteColor {
    text: string
  }
  interface SimplePaletteColorOptions {
    text?: string
  }
  interface Palette {
    dividerStrong: string
    tag: Record<TagHue, TagColor>
    ledger: LedgerColors
  }
  interface PaletteOptions {
    dividerStrong?: string
    tag?: Record<TagHue, TagColor>
    ledger?: LedgerColors
  }
  interface TypeBackground {
    highlighted1: string
  }
}

declare module '@mui/material/Typography' {
  interface TypographyPropsVariantOverrides {
    kpi: true
    amountLarge: true
    amount: true
    monoId: true
    wordmark: true
    wordmarkLarge: true
  }
}
