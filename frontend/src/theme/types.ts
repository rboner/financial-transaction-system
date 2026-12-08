import type { TagColor, TagHue } from './tokens'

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
  }
  interface PaletteOptions {
    dividerStrong?: string
    tag?: Record<TagHue, TagColor>
  }
  interface TypeBackground {
    highlighted1: string
  }
}
