import type { Components, Theme } from '@mui/material'
import type { TagHue } from './tokens'

const TAG_BY_COLOR: Partial<Record<string, TagHue>> = {
  success: 'green',
  error: 'red',
  warning: 'orange',
  info: 'blue',
  default: 'gray',
  primary: 'pine',
}

/** Shared overrides stay color-only and minimal; layout and spacing live in each component's `sx`. */
export const COMPONENTS: Components<Omit<Theme, 'components'>> = {
  MuiCssBaseline: {
    styleOverrides: {
      body: { fontVariantNumeric: 'tabular-nums', WebkitFontSmoothing: 'antialiased' },
    },
  },
  MuiButton: {
    defaultProps: { disableElevation: true },
    styleOverrides: {
      // Text and outlined buttons default to the `.main` fill as their label color; use the readable `.text`.
      textPrimary: ({ theme }) => ({ color: theme.palette.primary.text }),
      outlinedPrimary: ({ theme }) => ({ color: theme.palette.primary.text }),
      textError: ({ theme }) => ({ color: theme.palette.error.text }),
      outlinedError: ({ theme }) => ({ color: theme.palette.error.text }),
    },
  },
  MuiCard: {
    defaultProps: { variant: 'outlined' },
  },
  MuiPaper: {
    defaultProps: { elevation: 0 },
  },
  MuiFormHelperText: {
    styleOverrides: { root: ({ theme }) => ({ '&.Mui-error': { color: theme.palette.error.text } }) },
  },
  MuiFormLabel: {
    styleOverrides: { root: ({ theme }) => ({ '&.Mui-error': { color: theme.palette.error.text } }) },
  },
  MuiTab: {
    styleOverrides: { root: ({ theme }) => ({ '&.Mui-selected': { color: theme.palette.primary.text } }) },
  },
  // Opaque fill from the slot's subtle step with its strong step as the label, readable in both modes.
  MuiAlert: {
    styleOverrides: {
      standardError: ({ theme }) => ({ backgroundColor: theme.palette.error.light, color: theme.palette.error.dark }),
      standardSuccess: ({ theme }) => ({ backgroundColor: theme.palette.success.light, color: theme.palette.success.dark }),
      standardInfo: ({ theme }) => ({ backgroundColor: theme.palette.info.light, color: theme.palette.info.dark }),
      standardWarning: ({ theme }) => ({ backgroundColor: theme.palette.warning.light, color: theme.palette.warning.dark }),
    },
  },
  // Filled chips render from the paired tag colors instead of a white label on the vivid fill.
  MuiChip: {
    styleOverrides: {
      root: ({ theme, ownerState }) => {
        const hue = ownerState.variant !== 'outlined' ? TAG_BY_COLOR[ownerState.color ?? 'default'] : undefined
        if (!hue) return {}
        const tag = theme.palette.tag[hue]
        return { backgroundColor: tag.background, color: tag.foreground, fontWeight: 600 }
      },
    },
  },
}
