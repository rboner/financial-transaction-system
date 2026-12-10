import { Box, Typography } from '@mui/material'
import { useTranslation } from 'react-i18next'

/**
 * The Mizan mark: a beam over two equal columns, the left one filled and the right one outlined. It reads as a
 * T-account and a balance scale; both columns always keep the same height.
 */
export function BrandMark({ size = 32, color }: { size?: 16 | 32 | 48; color?: string }) {
  return (
    <Box
      component="svg"
      viewBox="0 0 32 32"
      aria-hidden="true"
      sx={{ width: size, height: size, flex: 'none', color: color ?? 'primary.main' }}
    >
      <rect x="0" y="4" width="32" height="4" fill="currentColor" />
      <rect x="2" y="12" width="12" height="16" fill="currentColor" />
      <rect x="19" y="13" width="10" height="14" fill="none" stroke="currentColor" strokeWidth="2" />
    </Box>
  )
}

/**
 * Mark and wordmark; the admin variant sets "Yönetim" under the wordmark so it fits the 240px sidebar, and the
 * compact one drops the wordmark on phones so the customer top bar fits the screen.
 */
export function BrandLockup({ admin = false, large = false, onDark = false, compact = false }: { admin?: boolean; large?: boolean; onDark?: boolean; compact?: boolean }) {
  const { t } = useTranslation('shell')
  return (
    <Box sx={{ display: 'flex', alignItems: 'center', gap: large ? 2 : 1.5, flex: 'none' }}>
      <BrandMark size={large ? 48 : 32} color={onDark ? 'common.white' : undefined} />
      <Box sx={{ display: compact ? { xs: 'none', sm: 'flex' } : 'flex', flexDirection: 'column' }}>
        <Typography variant={large ? 'wordmarkLarge' : 'wordmark'} sx={{ color: onDark ? 'common.white' : 'text.primary' }}>
          Hesap Defteri
        </Typography>
        {admin && (
          <Typography component="span" variant="caption" sx={{ color: 'text.secondary', fontWeight: 600 }}>
            {t('brand.admin')}
          </Typography>
        )}
      </Box>
    </Box>
  )
}
