import type { ThemeOptions } from '@mui/material'
import { FONTS } from './constants'

const heading = { fontFamily: FONTS.heading, fontWeight: 600, letterSpacing: 0 }

/** Sentence case everywhere: no uppercase transforms, they break the Turkish İ. */
export const TYPOGRAPHY: ThemeOptions['typography'] = {
  fontFamily: FONTS.body,
  h4: { fontFamily: FONTS.body, fontSize: '36px', fontWeight: 600, lineHeight: '44px' },
  h5: { ...heading, fontSize: '28px', lineHeight: '36px' },
  h6: { ...heading, fontSize: '22px', lineHeight: '28px' },
  subtitle1: { ...heading, fontSize: '18px', lineHeight: '24px' },
  subtitle2: { fontSize: '14px', fontWeight: 600, lineHeight: '20px' },
  body1: { fontSize: '16px', fontWeight: 400, lineHeight: '24px' },
  body2: { fontSize: '14px', fontWeight: 400, lineHeight: '20px' },
  button: { fontSize: '14px', fontWeight: 600, lineHeight: '20px', textTransform: 'none', letterSpacing: 0 },
  caption: { fontSize: '13px', fontWeight: 400, lineHeight: '18px' },
  overline: { fontSize: '13px', fontWeight: 600, lineHeight: '18px', textTransform: 'none', letterSpacing: 0 },
  // DESIGN.md roles that MUI has no variant for.
  kpi: { fontFamily: FONTS.body, fontSize: '28px', fontWeight: 600, lineHeight: '36px' },
  amountLarge: { fontFamily: FONTS.body, fontSize: '22px', fontWeight: 600, lineHeight: '28px' },
  amount: { fontFamily: FONTS.body, fontSize: '18px', fontWeight: 600, lineHeight: '24px' },
  monoId: { fontFamily: FONTS.mono, fontSize: '13px', fontWeight: 400, lineHeight: '20px' },
  wordmark: { ...heading, fontSize: '22px', lineHeight: '28px' },
  wordmarkLarge: { ...heading, fontSize: '32px', lineHeight: '38px' },
}
