import { getContrastRatio } from '@mui/material'
import { describe, expect, it } from 'vitest'
import { AA_NORMAL } from './contrast'
import { darkTheme, lightTheme } from './theme'
import { TAG_HUES } from './tokens'

const SEMANTIC_SLOTS = ['primary', 'secondary', 'success', 'error', 'warning', 'info'] as const

describe.each([
  ['light', lightTheme],
  ['dark', darkTheme],
])('%s theme', (_, theme) => {
  const { palette } = theme
  const surfaces = [palette.background.default, palette.background.paper, palette.background.highlighted1]

  it.each(SEMANTIC_SLOTS)('%s.text is readable on every surface', (slot) => {
    for (const surface of surfaces) {
      expect(getContrastRatio(palette[slot].text, surface)).toBeGreaterThanOrEqual(AA_NORMAL)
    }
  })

  it.each(SEMANTIC_SLOTS)('%s.contrastText is readable on its fill', (slot) => {
    expect(getContrastRatio(palette[slot].contrastText, palette[slot].main)).toBeGreaterThanOrEqual(AA_NORMAL)
  })

  it.each(TAG_HUES)('the %s badge label is readable on its fill', (hue) => {
    const tag = palette.tag[hue]
    expect(getContrastRatio(tag.foreground, tag.background)).toBeGreaterThanOrEqual(AA_NORMAL)
  })

  it('body text is readable on every surface', () => {
    for (const surface of surfaces) {
      expect(getContrastRatio(palette.text.primary, surface)).toBeGreaterThanOrEqual(AA_NORMAL)
      expect(getContrastRatio(palette.text.secondary, surface)).toBeGreaterThanOrEqual(AA_NORMAL)
      expect(getContrastRatio(palette.text.disabled, surface)).toBeGreaterThanOrEqual(AA_NORMAL)
    }
  })
})
