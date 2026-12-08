import { createTheme } from '@mui/material'
import { COMPONENTS } from './components'
import { buildPalette } from './palette'
import type { Mode } from './tokens'
import { TYPOGRAPHY } from './typography'

function createAppTheme(mode: Mode) {
  return createTheme({ palette: buildPalette(mode), typography: TYPOGRAPHY, components: COMPONENTS, shape: { borderRadius: 8 } })
}

export const lightTheme = createAppTheme('light')
export const darkTheme = createAppTheme('dark')
