import type { ReactNode } from 'react'
import { Box, Typography } from '@mui/material'

export interface StatItem {
  label: string
  value: ReactNode
  tone?: 'success' | 'error'
}

/** A row of figures separated by hairlines, used for report totals and statement balances. */
export function StatGrid({ items }: { items: StatItem[] }) {
  return (
    <Box
      sx={{
        display: 'grid',
        gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))',
        borderBottom: 1,
        borderColor: 'divider',
        '& > *': { borderRight: 1, borderColor: 'divider' },
      }}
    >
      {items.map((item) => (
        <Box key={item.label} sx={{ px: 3, py: 2 }}>
          <Typography variant="body2" sx={{ color: 'text.secondary' }}>
            {item.label}
          </Typography>
          <Typography variant="h6" component="p" sx={{ mt: 0.5, color: item.tone ? `${item.tone}.text` : 'text.primary' }}>
            {item.value}
          </Typography>
        </Box>
      ))}
    </Box>
  )
}
