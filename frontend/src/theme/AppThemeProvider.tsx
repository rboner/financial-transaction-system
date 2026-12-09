import { useMemo, type ReactNode } from 'react'
import { CssBaseline, ThemeProvider, useMediaQuery } from '@mui/material'
import { LocalizationProvider } from '@mui/x-date-pickers/LocalizationProvider'
import { AdapterDayjs } from '@mui/x-date-pickers/AdapterDayjs'
import { enUS, esES, trTR } from '@mui/x-date-pickers/locales'
import 'dayjs/locale/es'
import 'dayjs/locale/tr'
import type { Language } from '../i18n/languages'
import { useLanguageStore } from '../i18n/languageStore'
import { useColorModeStore } from './colorModeStore'
import { createAppTheme } from './theme'

const PICKER_LOCALES: Record<Language, typeof trTR> = { tr: trTR, en: enUS, es: esES }

export function AppThemeProvider({ children }: { children: ReactNode }) {
  const preference = useColorModeStore((state) => state.preference)
  const language = useLanguageStore((state) => state.language)
  const systemPrefersDark = useMediaQuery('(prefers-color-scheme: dark)')
  const mode = preference === 'dark' || (preference === 'system' && systemPrefersDark) ? 'dark' : 'light'
  const theme = useMemo(() => createAppTheme(mode, language), [mode, language])

  return (
    <ThemeProvider theme={theme}>
      <CssBaseline />
      <LocalizationProvider
        dateAdapter={AdapterDayjs}
        adapterLocale={language}
        localeText={PICKER_LOCALES[language].components.MuiLocalizationProvider.defaultProps.localeText}
      >
        {children}
      </LocalizationProvider>
    </ThemeProvider>
  )
}
