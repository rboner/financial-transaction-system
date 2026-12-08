import { getContrastRatio } from '@mui/material'

/** WCAG 2.1 AA for normal-size text. Amounts, badges and captions in this app are all small text. */
export const AA_NORMAL = 4.5

/** White or black label for a fill. White wins whenever it clears AA; otherwise the higher ratio. */
export function readableOn(background: string): string {
  const onWhite = getContrastRatio(background, '#FFFFFF')
  return onWhite >= AA_NORMAL || onWhite >= getContrastRatio(background, '#000000') ? '#FFFFFF' : '#000000'
}

/** The first step of a scale that clears AA against every given surface; the last step if none does. */
export function firstStepClearingAA(scale: Record<number, string>, steps: readonly number[], surfaces: readonly string[]): string {
  const clears = (step: number) => surfaces.every((surface) => getContrastRatio(scale[step], surface) >= AA_NORMAL)
  return scale[steps.find(clears) ?? steps[steps.length - 1]]
}
