import type { ReactNode } from 'react'
import { Alert, Box, Typography } from '@mui/material'
import { useTranslation } from 'react-i18next'
import { describeError } from '../lib/errors'

export function ErrorNotice({ error }: { error: unknown }) {
  useTranslation() // re-renders on a language switch, since describeError reads the active language
  if (!error) return null
  return (
    <Alert severity="error" sx={{ m: 2 }}>
      {describeError(error)}
    </Alert>
  )
}

export function EmptyState({ title, children }: { title: string; children?: ReactNode }) {
  return (
    <Box sx={{ py: 6, px: 3, textAlign: 'center' }}>
      <Typography variant="subtitle1">{title}</Typography>
      {children && (
        <Box sx={{ mt: 1, color: 'text.secondary', typography: 'body2' }}>
          {children}
        </Box>
      )}
    </Box>
  )
}

export function LoadingState() {
  const { t } = useTranslation()
  return (
    <Typography variant="body2" sx={{ color: 'text.secondary', p: 3 }}>
      {t('loading')}
    </Typography>
  )
}
