import { getContrastRatio } from '@mui/material'

/** WCAG 2.1 AA for normal-size text. Amounts, badges and captions in this app are all small text. */
export const AA_NORMAL = 4.5

/** White or black label for a fill. White wins whenever it clears AA; otherwise the higher ratio. */
export function readableOn(background: string): string {
  const onWhite = getContrastRatio(background, '#FFFFFF')
  return onWhite >= AA_NORMAL || onWhite >= getContrastRatio(background, '#000000') ? '#FFFFFF' : '#000000'
}

/** The first step of a scale that clears AA against a surface; the last step if none does. */
export function firstStepClearingAA(scale: Record<number, string>, steps: readonly number[], surface: string): string {
  const step = steps.find((candidate) => getContrastRatio(scale[candidate], surface) >= AA_NORMAL) ?? steps[steps.length - 1]
  return scale[step]
}
