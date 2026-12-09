import { useState } from 'react'
import { NavLink, Outlet } from 'react-router'
import {
  AppBar,
  Box,
  Button,
  Divider,
  Drawer,
  IconButton,
  List,
  ListItemButton,
  ListItemIcon,
  ListItemText,
  ToggleButton,
  ToggleButtonGroup,
  Toolbar,
  Tooltip,
  Typography,
  useMediaQuery,
  useTheme,
} from '@mui/material'
import WalletIcon from '@material-symbols/svg-400/rounded/account_balance_wallet.svg?react'
import ChartIcon from '@material-symbols/svg-400/rounded/bar_chart.svg?react'
import PersonIcon from '@material-symbols/svg-400/rounded/person.svg?react'
import GroupIcon from '@material-symbols/svg-400/rounded/group.svg?react'
import ReceiptIcon from '@material-symbols/svg-400/rounded/receipt_long.svg?react'
import CheckIcon from '@material-symbols/svg-400/rounded/fact_check.svg?react'
import LogoutIcon from '@material-symbols/svg-400/rounded/logout.svg?react'
import LightIcon from '@material-symbols/svg-400/rounded/light_mode.svg?react'
import DarkIcon from '@material-symbols/svg-400/rounded/dark_mode.svg?react'
import AutoIcon from '@material-symbols/svg-400/rounded/brightness_auto.svg?react'
import MenuIcon from '@material-symbols/svg-400/rounded/menu.svg?react'
import HistoryIcon from '@material-symbols/svg-400/rounded/manage_history.svg?react'
import { useAuth, useCurrentUser } from '../auth/AuthContext'
import { useColorModeStore, type ColorModePreference } from '../theme/colorModeStore'
import { Icon, type MaterialSymbol } from './Icon'

const DRAWER_WIDTH = 248

interface NavItem {
  to: string
  label: string
  icon: MaterialSymbol
}

const CUSTOMER_LINKS: NavItem[] = [
  { to: '/hesaplar', label: 'Hesaplarım', icon: WalletIcon },
  { to: '/raporlar', label: 'Raporlar', icon: ChartIcon },
  { to: '/profil', label: 'Profilim', icon: PersonIcon },
]

const ADMIN_LINKS: NavItem[] = [
  { to: '/musteriler', label: 'Müşteriler', icon: GroupIcon },
  { to: '/islemler', label: 'Tüm işlemler', icon: ReceiptIcon },
  { to: '/raporlar', label: 'Raporlar', icon: ChartIcon },
  { to: '/mutabakat', label: 'Mutabakat', icon: CheckIcon },
  { to: '/denetim', label: 'Denetim kaydı', icon: HistoryIcon },
]

export function AppLayout() {
  const theme = useTheme()
  const isDesktop = useMediaQuery(theme.breakpoints.up('md'))
  const [mobileOpen, setMobileOpen] = useState(false)

  const navigation = <Navigation onNavigate={() => setMobileOpen(false)} />

  return (
    <Box sx={{ display: 'flex', minHeight: '100vh', bgcolor: 'background.default' }}>
      {isDesktop ? (
        <Drawer
          variant="permanent"
          sx={{ width: DRAWER_WIDTH, flexShrink: 0, '& .MuiDrawer-paper': { width: DRAWER_WIDTH } }}
        >
          {navigation}
        </Drawer>
      ) : (
        <>
          <AppBar position="fixed" color="inherit" elevation={0} sx={{ borderBottom: 1, borderColor: 'divider' }}>
            <Toolbar>
              <IconButton edge="start" aria-label="Menüyü aç" onClick={() => setMobileOpen(true)}>
                <Icon symbol={MenuIcon} />
              </IconButton>
              <Brand />
            </Toolbar>
          </AppBar>
          <Drawer
            open={mobileOpen}
            onClose={() => setMobileOpen(false)}
            sx={{ '& .MuiDrawer-paper': { width: DRAWER_WIDTH } }}
          >
            {navigation}
          </Drawer>
        </>
      )}
      <Box component="main" sx={{ flexGrow: 1, minWidth: 0, px: { xs: 2, md: 5 }, pt: { xs: 10, md: 4 }, pb: 8 }}>
        <Box sx={{ maxWidth: 1180 }}>
          <Outlet />
        </Box>
      </Box>
    </Box>
  )
}

function Navigation({ onNavigate }: { onNavigate: () => void }) {
  const user = useCurrentUser()
  const { logout } = useAuth()
  const links = user.role === 'ADMIN' ? ADMIN_LINKS : CUSTOMER_LINKS

  return (
    <Box sx={{ display: 'flex', flexDirection: 'column', height: '100%' }}>
      <Toolbar>
        <Brand />
      </Toolbar>
      <List component="nav" aria-label="Ana menü" sx={{ px: 1 }}>
        {links.map((link) => (
          <ListItemButton
            key={link.to}
            component={NavLink}
            to={link.to}
            onClick={onNavigate}
            sx={{
              borderRadius: 1,
              mb: 0.5,
              '&.active': { bgcolor: 'action.selected', color: 'primary.text', '& .MuiListItemIcon-root': { color: 'primary.text' } },
            }}
          >
            <ListItemIcon sx={{ minWidth: 36 }}>
              <Icon symbol={link.icon} fontSize="small" />
            </ListItemIcon>
            <ListItemText primary={link.label} slotProps={{ primary: { variant: 'body2', fontWeight: 'medium' } }} />
          </ListItemButton>
        ))}
      </List>
      <Box sx={{ mt: 'auto', p: 2 }}>
        <AppearanceToggle />
        <Divider sx={{ my: 2 }} />
        <Typography variant="subtitle2">{user.username}</Typography>
        <Typography variant="caption" sx={{ color: 'text.secondary' }}>
          {user.role === 'ADMIN' ? 'Yönetici' : 'Müşteri'}
        </Typography>
        <Button
          fullWidth
          variant="outlined"
          color="inherit"
          startIcon={<Icon symbol={LogoutIcon} />}
          onClick={logout}
          sx={{ mt: 1.5, borderColor: 'divider' }}
        >
          Çıkış yap
        </Button>
      </Box>
    </Box>
  )
}

function Brand() {
  return (
    <Box sx={{ display: 'flex', alignItems: 'center', gap: 1.25 }}>
      <BrandMark />
      <Typography variant="subtitle1" component="span">
        Hesap Defteri
      </Typography>
    </Box>
  )
}

/** The mark is two ledger rules crossed by a column: fixed brand colors, the same in both modes. */
export function BrandMark() {
  return (
    <Box
      component="svg"
      viewBox="0 0 32 32"
      aria-hidden="true"
      sx={{ width: 28, height: 28, flex: 'none', '& rect': { fill: (theme) => theme.palette.primary.main } }}
    >
      <rect width="32" height="32" rx="7" />
      <Box
        component="path"
        d="M16 7v18M9 12h14M9 20h14"
        sx={{ stroke: (theme) => theme.palette.primary.contrastText, strokeWidth: 2.4, strokeLinecap: 'round' }}
      />
    </Box>
  )
}

const APPEARANCE_OPTIONS: { value: ColorModePreference; label: string; icon: MaterialSymbol }[] = [
  { value: 'light', label: 'Açık', icon: LightIcon },
  { value: 'system', label: 'Sistem', icon: AutoIcon },
  { value: 'dark', label: 'Koyu', icon: DarkIcon },
]

function AppearanceToggle() {
  const { preference, setPreference } = useColorModeStore()
  return (
    <ToggleButtonGroup
      exclusive
      fullWidth
      size="small"
      value={preference}
      aria-label="Görünüm"
      onChange={(_, value: ColorModePreference | null) => value && setPreference(value)}
    >
      {APPEARANCE_OPTIONS.map((option) => (
        <Tooltip key={option.value} title={option.label}>
          <ToggleButton value={option.value} aria-label={option.label}>
            <Icon symbol={option.icon} fontSize="small" />
          </ToggleButton>
        </Tooltip>
      ))}
    </ToggleButtonGroup>
  )
}
