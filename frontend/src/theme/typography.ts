import type { ThemeOptions } from '@mui/material'

export const TYPOGRAPHY: ThemeOptions['typography'] = {
  fontFamily: "'Inter Variable', system-ui, sans-serif",
  h4: { fontSize: '32px', fontWeight: 700, lineHeight: '40px' },
  h5: { fontSize: '24px', fontWeight: 700, lineHeight: '32px' },
  h6: { fontSize: '18px', fontWeight: 600, lineHeight: '28px' },
  subtitle1: { fontSize: '16px', fontWeight: 600, lineHeight: '24px' },
  subtitle2: { fontSize: '14px', fontWeight: 600, lineHeight: '20px' },
  body1: { fontSize: '16px', fontWeight: 400, lineHeight: '24px' },
  body2: { fontSize: '14px', fontWeight: 400, lineHeight: '20px' },
  button: { fontSize: '14px', fontWeight: 600, lineHeight: '20px', textTransform: 'none' },
  caption: { fontSize: '12px', fontWeight: 400, lineHeight: '18px' },
  overline: { fontSize: '12px', fontWeight: 500, lineHeight: '18px', textTransform: 'none' },
}
