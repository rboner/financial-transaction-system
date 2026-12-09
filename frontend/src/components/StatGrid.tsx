import type { ReactNode } from 'react'
import { Box, Typography } from '@mui/material'

export interface StatItem {
  label: string
  value: ReactNode
  /** Incoming money reads in success green; everything else, outgoing money included, stays in ink. */
  tone?: 'success'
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
          <Typography variant="subtitle2" component="p" sx={{ color: 'text.secondary' }}>
            {item.label}
          </Typography>
          <Typography component="p" sx={{ mt: 0.5, fontSize: 28, lineHeight: '36px', fontWeight: 600, color: item.tone ? `${item.tone}.text` : 'text.primary' }}>
            {item.value}
          </Typography>
        </Box>
      ))}
    </Box>
  )
}
