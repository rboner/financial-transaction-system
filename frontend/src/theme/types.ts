import type { TagColor, TagHue } from './tokens'

/** The ledger devices of the Mizan identity. */
export interface LedgerColors {
  axis: string
  ink: string
  tertiary: string
  chartOut: string
  focus: string
}

declare module '@mui/material/styles' {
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
