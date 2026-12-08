import { alpha, type PaletteOptions } from '@mui/material'
import { COLORS, SURFACES } from './constants'
import { readableOn } from './contrast'
import { buildTagColors, HUE_TOKENS, textColor, type Mode, type TagHue } from './tokens'
import './types'

function semanticSlot(mode: Mode, hue: TagHue) {
  const tokens = HUE_TOKENS[mode][hue]
  return {
    light: tokens.subtle,
    main: tokens.solid,
    dark: tokens.strong,
    contrastText: readableOn(tokens.solid),
    text: textColor(mode, hue),
  }
}

/**
 * Money leaving an account renders in `error`, money arriving in `success`, so the ledger colors follow
 * the semantic slots in both modes instead of being hard-coded.
 */
export function buildPalette(mode: Mode): PaletteOptions {
  const ink = mode === 'light' ? '#000000' : '#FFFFFF'
  return {
    mode,
    primary: semanticSlot(mode, 'pine'),
    secondary: semanticSlot(mode, 'blue'),
    success: semanticSlot(mode, 'green'),
    error: semanticSlot(mode, 'red'),
    warning: semanticSlot(mode, 'orange'),
    info: semanticSlot(mode, 'blue'),
    grey: COLORS.gray,
    background: SURFACES[mode],
    text: {
      primary: mode === 'light' ? COLORS.gray[900] : '#F2F5F3',
      secondary: alpha(ink, mode === 'light' ? 0.62 : 0.7),
      disabled: alpha(ink, 0.38),
    },
    divider: alpha(ink, mode === 'light' ? 0.12 : 0.14),
    dividerStrong: alpha(ink, mode === 'light' ? 0.24 : 0.28),
    action: {
      hover: alpha(ink, 0.05),
      selected: alpha(ink, 0.09),
      focus: alpha(ink, 0.12),
    },
    tag: buildTagColors(mode),
  }
}
