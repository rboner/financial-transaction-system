import type { PaletteOptions } from '@mui/material'
import { MIZAN } from './constants'
import { readableOn } from './contrast'
import { buildTagColors, HUE_TOKENS, type Mode, type TagHue } from './tokens'
import './types'

function semanticSlot(mode: Mode, hue: TagHue) {
  const tokens = HUE_TOKENS[mode][hue]
  return {
    light: tokens.subtle,
    main: tokens.solid,
    dark: tokens.strong,
    contrastText: readableOn(tokens.solid),
    text: tokens.solid,
  }
}

/**
 * Money arriving renders in `success`; money leaving stays in ink with a minus sign, because red means an error
 * or a failure only. The ochre `ledger.axis` is a 2px rule between the out and in columns, never text or fill.
 */
export function buildPalette(mode: Mode): PaletteOptions {
  const m = MIZAN[mode]
  return {
    mode,
    primary: { ...semanticSlot(mode, 'pine'), dark: m.primaryHover },
    secondary: semanticSlot(mode, 'gray'),
    success: semanticSlot(mode, 'green'),
    error: semanticSlot(mode, 'red'),
    warning: semanticSlot(mode, 'orange'),
    info: semanticSlot(mode, 'blue'),
    background: { default: m.background, paper: m.surface, highlighted1: m.surfaceSunken },
    text: { primary: m.textPrimary, secondary: m.textSecondary, disabled: m.textTertiary },
    divider: m.divider,
    dividerStrong: m.inputBorder,
    action: {
      hover: mode === 'light' ? 'rgba(20, 35, 42, 0.04)' : 'rgba(227, 234, 240, 0.06)',
      selected: m.primarySubtle,
      focus: 'rgba(31, 111, 134, 0.16)',
    },
    tag: buildTagColors(mode),
    ledger: { axis: m.axis, ink: m.textPrimary, tertiary: m.textTertiary, chartOut: m.chartOut, focus: m.focusRing },
  }
}
