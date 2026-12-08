import type { ReactNode } from 'react'
import { CssBaseline, ThemeProvider, useMediaQuery } from '@mui/material'
import { LocalizationProvider } from '@mui/x-date-pickers/LocalizationProvider'
import { AdapterDayjs } from '@mui/x-date-pickers/AdapterDayjs'
import { trTR } from '@mui/x-date-pickers/locales'
import 'dayjs/locale/tr'
import { useColorModeStore } from './colorModeStore'
import { darkTheme, lightTheme } from './theme'

export function AppThemeProvider({ children }: { children: ReactNode }) {
  const preference = useColorModeStore((state) => state.preference)
  const systemPrefersDark = useMediaQuery('(prefers-color-scheme: dark)')
  const dark = preference === 'dark' || (preference === 'system' && systemPrefersDark)

  return (
    <ThemeProvider theme={dark ? darkTheme : lightTheme}>
      <CssBaseline />
      <LocalizationProvider
        dateAdapter={AdapterDayjs}
        adapterLocale="tr"
        localeText={trTR.components.MuiLocalizationProvider.defaultProps.localeText}
      >
        {children}
      </LocalizationProvider>
    </ThemeProvider>
  )
}
