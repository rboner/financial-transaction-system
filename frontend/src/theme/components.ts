import type { Components, Theme } from '@mui/material'
import type {} from '@mui/x-date-pickers/themeAugmentation'
import type { TagHue } from './tokens'

const TAG_BY_COLOR: Partial<Record<string, TagHue>> = {
  success: 'green',
  error: 'red',
  warning: 'orange',
  info: 'blue',
  default: 'gray',
  primary: 'pine',
}

/** Only floating layers get a shadow; panels and tables stay flat with a 1px rule. */
const FLOATING_SHADOW = '0 8px 24px rgba(10, 30, 38, 0.16)'

/**
 * Mizan component rules: 4px controls, 6px panels, 2px chips, labels above fields, ruled tables.
 * Layout and spacing stay in each component's `sx`.
 */
export const COMPONENTS: Components<Omit<Theme, 'components'>> = {
  MuiCssBaseline: {
    styleOverrides: (theme) => ({
      body: { fontVariantNumeric: 'tabular-nums lining-nums', WebkitFontSmoothing: 'antialiased' },
      '*:focus-visible': { outline: `2px solid ${theme.palette.ledger.focus}`, outlineOffset: 2 },
    }),
  },
  MuiTypography: {
    defaultProps: {
      variantMapping: { kpi: 'p', amountLarge: 'p', amount: 'p', monoId: 'span', wordmark: 'span', wordmarkLarge: 'span' },
    },
  },
  MuiButton: {
    defaultProps: { disableElevation: true },
    styleOverrides: {
      root: { minHeight: 40, paddingInline: 16, borderRadius: 4 },
      sizeSmall: { minHeight: 32, paddingInline: 12 },
      containedPrimary: ({ theme }) => ({ '&:hover': { backgroundColor: theme.palette.primary.dark } }),
      textPrimary: ({ theme }) => ({ color: theme.palette.primary.text }),
      // The secondary button: a 1px input-border outline with an ink label.
      outlinedPrimary: ({ theme }) => ({ color: theme.palette.text.primary, borderColor: theme.palette.dividerStrong }),
      textError: ({ theme }) => ({ color: theme.palette.error.text }),
      outlinedError: ({ theme }) => ({ color: theme.palette.error.text, borderColor: theme.palette.error.main }),
    },
  },
  MuiCard: {
    defaultProps: { variant: 'outlined' },
    styleOverrides: { root: { borderRadius: 6 } },
  },
  MuiPaper: {
    defaultProps: { elevation: 0 },
    styleOverrides: { outlined: ({ theme }) => ({ borderColor: theme.palette.divider }) },
  },
  MuiDialog: { styleOverrides: { paper: { borderRadius: 6, boxShadow: FLOATING_SHADOW } } },
  MuiDrawer: { styleOverrides: { paper: { boxShadow: FLOATING_SHADOW } } },
  MuiPopover: { styleOverrides: { paper: { borderRadius: 6, boxShadow: FLOATING_SHADOW } } },
  MuiMenu: { styleOverrides: { paper: { borderRadius: 6, boxShadow: FLOATING_SHADOW } } },
  MuiTooltip: { styleOverrides: { tooltip: { borderRadius: 4, fontSize: 13 } } },
  // Labels sit above the field, never floating inside it.
  MuiInputLabel: {
    defaultProps: { shrink: true },
    styleOverrides: {
      root: ({ theme }) => ({
        position: 'relative',
        transform: 'none',
        marginBottom: 6,
        fontSize: 13,
        fontWeight: 600,
        lineHeight: '18px',
        color: theme.palette.text.secondary,
        whiteSpace: 'normal',
        '&.Mui-focused': { color: theme.palette.text.secondary },
        '&.Mui-error': { color: theme.palette.error.text },
      }),
    },
  },
  MuiOutlinedInput: {
    styleOverrides: {
      root: ({ theme }) => ({
        borderRadius: 4,
        backgroundColor: theme.palette.background.paper,
        '& .MuiOutlinedInput-notchedOutline': { borderColor: theme.palette.dividerStrong, top: 0 },
        '& .MuiOutlinedInput-notchedOutline legend': { display: 'none' },
      }),
    },
  },
  MuiPickersOutlinedInput: {
    styleOverrides: {
      root: ({ theme }) => ({
        borderRadius: 4,
        backgroundColor: theme.palette.background.paper,
        '& .MuiPickersOutlinedInput-notchedOutline': { borderColor: theme.palette.dividerStrong, top: 0 },
        '& .MuiPickersOutlinedInput-notchedOutline legend': { display: 'none' },
      }),
    },
  },
  MuiFormHelperText: {
    styleOverrides: { root: ({ theme }) => ({ marginInline: 0, '&.Mui-error': { color: theme.palette.error.text } }) },
  },
  MuiFormLabel: {
    styleOverrides: { root: ({ theme }) => ({ '&.Mui-error': { color: theme.palette.error.text } }) },
  },
  MuiTab: {
    styleOverrides: {
      root: ({ theme }) => ({
        textTransform: 'none',
        fontWeight: 600,
        minHeight: 48,
        color: theme.palette.text.secondary,
        '&.Mui-selected': { color: theme.palette.primary.text },
      }),
    },
  },
  MuiTabs: { styleOverrides: { indicator: { height: 3 } } },
  MuiTableCell: {
    styleOverrides: {
      root: ({ theme }) => ({ borderBottomColor: theme.palette.divider }),
      head: ({ theme }) => ({
        backgroundColor: theme.palette.background.highlighted1,
        color: theme.palette.text.secondary,
        fontSize: 13,
        fontWeight: 600,
        lineHeight: '18px',
        whiteSpace: 'nowrap',
      }),
    },
  },
  MuiToggleButton: {
    styleOverrides: {
      root: ({ theme }) => ({
        borderRadius: 4,
        textTransform: 'none',
        borderColor: theme.palette.divider,
        '&.Mui-selected': { backgroundColor: theme.palette.primary.light, color: theme.palette.primary.dark },
      }),
    },
  },
  MuiAlert: {
    styleOverrides: {
      root: { borderRadius: 6, borderWidth: 1, borderStyle: 'solid' },
      standardError: ({ theme }) => ({ backgroundColor: theme.palette.error.light, color: theme.palette.error.dark, borderColor: theme.palette.error.main }),
      standardSuccess: ({ theme }) => ({ backgroundColor: theme.palette.success.light, color: theme.palette.success.dark, borderColor: theme.palette.success.main }),
      standardInfo: ({ theme }) => ({ backgroundColor: theme.palette.info.light, color: theme.palette.info.dark, borderColor: theme.palette.info.main }),
      standardWarning: ({ theme }) => ({ backgroundColor: theme.palette.warning.light, color: theme.palette.warning.dark, borderColor: theme.palette.warning.main }),
    },
  },
  // Rectangular status tags from the paired tint and label colors, never pills.
  MuiChip: {
    styleOverrides: {
      root: ({ theme, ownerState }) => {
        const base = { borderRadius: 2, height: 24, fontWeight: 600, fontSize: 13 }
        const hue = ownerState.variant !== 'outlined' ? TAG_BY_COLOR[ownerState.color ?? 'default'] : undefined
        if (!hue) return base
        const tag = theme.palette.tag[hue]
        return { ...base, backgroundColor: tag.background, color: tag.foreground, '& .MuiChip-icon': { color: tag.foreground } }
      },
      label: { paddingInline: 6 },
      icon: { marginLeft: 6, marginRight: -2, fontSize: 16 },
    },
  },
}
