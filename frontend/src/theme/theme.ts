import { createTheme } from '@mui/material'
import { enUS, esES, trTR, type Localization } from '@mui/material/locale'
import type { Language } from '../i18n/languages'
import { COMPONENTS } from './components'
import { buildPalette } from './palette'
import type { Mode } from './tokens'
import { TYPOGRAPHY } from './typography'

const MUI_LOCALES: Record<Language, Localization> = { tr: trTR, en: enUS, es: esES }

export function createAppTheme(mode: Mode, language: Language = 'tr') {
  return createTheme(
    { palette: buildPalette(mode), typography: TYPOGRAPHY, components: COMPONENTS, shape: { borderRadius: 8 } },
    MUI_LOCALES[language],
  )
}

export const lightTheme = createAppTheme('light')
export const darkTheme = createAppTheme('dark')
