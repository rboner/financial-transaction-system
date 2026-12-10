import { getContrastRatio } from '@mui/material'

/** WCAG 2.1 AA for normal-size text. Amounts, badges and captions in this app are all small text. */
export const AA_NORMAL = 4.5

/** White or near-black label for a fill. White wins whenever it clears AA; otherwise the higher ratio. */
export function readableOn(background: string, dark = '#0A2A33'): string {
  const onWhite = getContrastRatio(background, '#FFFFFF')
  return onWhite >= AA_NORMAL || onWhite >= getContrastRatio(background, dark) ? '#FFFFFF' : dark
}
