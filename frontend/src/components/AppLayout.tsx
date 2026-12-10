import { useState, type MouseEvent } from 'react'
import { NavLink, Outlet, useNavigate } from 'react-router'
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
  Popover,
  Stack,
  ToggleButton,
  ToggleButtonGroup,
  Toolbar,
  Tooltip,
  Typography,
  useMediaQuery,
  useTheme,
} from '@mui/material'
import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import ChartIcon from '@material-symbols/svg-400/outlined/bar_chart.svg?react'
import GroupIcon from '@material-symbols/svg-400/outlined/group.svg?react'
import ReceiptIcon from '@material-symbols/svg-400/outlined/receipt_long.svg?react'
import CheckIcon from '@material-symbols/svg-400/outlined/fact_check.svg?react'
import LogoutIcon from '@material-symbols/svg-400/outlined/logout.svg?react'
import LightIcon from '@material-symbols/svg-400/outlined/light_mode.svg?react'
import DarkIcon from '@material-symbols/svg-400/outlined/dark_mode.svg?react'
import AutoIcon from '@material-symbols/svg-400/outlined/brightness_auto.svg?react'
import MenuIcon from '@material-symbols/svg-400/outlined/menu.svg?react'
import HistoryIcon from '@material-symbols/svg-400/outlined/manage_history.svg?react'
import PersonIcon from '@material-symbols/svg-400/outlined/person.svg?react'
import ExpandIcon from '@material-symbols/svg-400/outlined/keyboard_arrow_down.svg?react'
import { api } from '../api/endpoints'
import { useAuth, useCurrentUser } from '../auth/AuthContext'
import type { Resources } from '../i18n/resources'
import { useColorModeStore, type ColorModePreference } from '../theme/colorModeStore'
import { BrandLockup } from './Brand'
import { Icon, type MaterialSymbol } from './Icon'
import { LanguageSwitcher } from './LanguageSwitcher'

const SIDEBAR_WIDTH = 240

interface NavItem {
  to: string
  labelKey: keyof Resources['shell']['nav']
  icon: MaterialSymbol
}

const CUSTOMER_LINKS: Omit<NavItem, 'icon'>[] = [
  { to: '/hesaplar', labelKey: 'accounts' },
  { to: '/raporlar', labelKey: 'reports' },
]

const ADMIN_LINKS: NavItem[] = [
  { to: '/musteriler', labelKey: 'customers', icon: GroupIcon },
  { to: '/islemler', labelKey: 'transactions', icon: ReceiptIcon },
  { to: '/raporlar', labelKey: 'reports', icon: ChartIcon },
  { to: '/mutabakat', labelKey: 'reconciliation', icon: CheckIcon },
  { to: '/denetim', labelKey: 'auditLog', icon: HistoryIcon },
]

/** Admins work in a back office with a 240px sidebar; customers get a top bar over a 960px column. */
export function AppLayout() {
  const user = useCurrentUser()
  return user.role === 'ADMIN' ? <AdminLayout /> : <CustomerLayout />
}

function CustomerLayout() {
  const { t } = useTranslation('shell')
  return (
    <Box sx={{ minHeight: '100vh', bgcolor: 'background.default' }}>
      <AppBar position="sticky" color="inherit" elevation={0} sx={{ bgcolor: 'background.paper', borderBottom: 1, borderColor: 'divider' }}>
        <Toolbar sx={{ minHeight: { xs: 56 }, maxWidth: 960 + 48, width: '100%', mx: 'auto', px: { xs: 2, sm: 3 }, gap: { xs: 2, sm: 4 } }}>
          <BrandLockup compact />
          <Box component="nav" aria-label={t('menu.label')} sx={{ display: 'flex', alignSelf: 'stretch', gap: { xs: 2, sm: 3 } }}>
            {CUSTOMER_LINKS.map((link) => (
              <Box
                key={link.to}
                component={NavLink}
                to={link.to}
                sx={{
                  display: 'flex',
                  alignItems: 'center',
                  typography: 'subtitle2',
                  color: 'text.secondary',
                  textDecoration: 'none',
                  borderBottom: 3,
                  borderColor: 'transparent',
                  '&.active': { color: 'primary.text', borderColor: 'primary.main' },
                  '&:hover': { color: 'text.primary' },
                }}
              >
                {t(`nav.${link.labelKey}`)}
              </Box>
            ))}
          </Box>
          <Box sx={{ ml: 'auto' }}>
            <UserMenu />
          </Box>
        </Toolbar>
      </AppBar>
      <Box component="main" sx={{ maxWidth: 960, mx: 'auto', px: { xs: 2, sm: 3 }, pt: 4, pb: 8 }}>
        <Outlet />
      </Box>
    </Box>
  )
}

function UserMenu() {
  const { t } = useTranslation('shell')
  const user = useCurrentUser()
  const { logout } = useAuth()
  const navigate = useNavigate()
  const profile = useQuery({ queryKey: ['profile'], queryFn: api.myProfile })
  const [anchor, setAnchor] = useState<HTMLElement | null>(null)
  const name = profile.data ? `${profile.data.firstName} ${profile.data.lastName}` : user.username

  return (
    <>
      <Button
        color="inherit"
        startIcon={<Icon symbol={PersonIcon} />}
        endIcon={<Icon symbol={ExpandIcon} />}
        aria-label={name}
        aria-haspopup="dialog"
        aria-expanded={anchor !== null}
        onClick={(event: MouseEvent<HTMLElement>) => setAnchor(event.currentTarget)}
        sx={{ color: 'text.primary', minWidth: 0, '& .MuiButton-startIcon': { display: { sm: 'none' }, mr: 0 } }}
      >
        {/* On a phone the button shrinks to its icons so the bar fits; the name stays its accessible label. */}
        <Box component="span" sx={{ display: { xs: 'none', sm: 'inline' } }}>
          {name}
        </Box>
      </Button>
      {/* A Popover, not a Menu: it holds toggle groups, which need Tab and their own arrow keys. */}
      <Popover
        open={anchor !== null}
        anchorEl={anchor}
        onClose={() => setAnchor(null)}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}
        transformOrigin={{ vertical: 'top', horizontal: 'right' }}
        slotProps={{ paper: { role: 'dialog', 'aria-label': name, sx: { width: 280, py: 1 } } }}
      >
        <Box sx={{ px: 1 }}>
          <Button
            fullWidth
            color="inherit"
            startIcon={<Icon symbol={PersonIcon} />}
            onClick={() => {
              setAnchor(null)
              navigate('/profil')
            }}
            sx={{ justifyContent: 'flex-start', px: 1 }}
          >
            {t('nav.profile')}
          </Button>
        </Box>
        <Divider sx={{ my: 1 }} />
        <Box sx={{ px: 2 }}>
          <Typography variant="caption" component="p" sx={{ color: 'text.secondary', fontWeight: 600, mb: 0.75 }}>
            {t('appearance.label')}
          </Typography>
          <AppearanceToggle />
          <Typography variant="caption" component="p" sx={{ color: 'text.secondary', fontWeight: 600, mt: 1.5, mb: 0.75 }}>
            {t('user.language')}
          </Typography>
          <LanguageSwitcher fullWidth />
        </Box>
        <Divider sx={{ my: 1 }} />
        <Box sx={{ px: 1 }}>
          <Button fullWidth color="inherit" startIcon={<Icon symbol={LogoutIcon} />} onClick={logout} sx={{ justifyContent: 'flex-start', px: 1 }}>
            {t('user.signOut')}
          </Button>
        </Box>
      </Popover>
    </>
  )
}

function AdminLayout() {
  const { t } = useTranslation('shell')
  const theme = useTheme()
  const isDesktop = useMediaQuery(theme.breakpoints.up('md'))
  const [mobileOpen, setMobileOpen] = useState(false)
  const sidebarSx = { width: SIDEBAR_WIDTH, bgcolor: 'background.highlighted1', borderRight: 1, borderColor: 'divider', boxShadow: 'none' }
  const navigation = <AdminNavigation onNavigate={() => setMobileOpen(false)} />

  return (
    <Box sx={{ display: 'flex', minHeight: '100vh', bgcolor: 'background.default' }}>
      {isDesktop ? (
        <Drawer variant="permanent" sx={{ width: SIDEBAR_WIDTH, flexShrink: 0, '& .MuiDrawer-paper': sidebarSx }}>
          {navigation}
        </Drawer>
      ) : (
        <>
          <AppBar position="fixed" color="inherit" elevation={0} sx={{ bgcolor: 'background.paper', borderBottom: 1, borderColor: 'divider' }}>
            <Toolbar>
              <IconButton edge="start" aria-label={t('menu.open')} onClick={() => setMobileOpen(true)}>
                <Icon symbol={MenuIcon} />
              </IconButton>
              <BrandLockup admin />
            </Toolbar>
          </AppBar>
          <Drawer open={mobileOpen} onClose={() => setMobileOpen(false)} sx={{ '& .MuiDrawer-paper': sidebarSx }}>
            {navigation}
          </Drawer>
        </>
      )}
      <Box component="main" sx={{ flexGrow: 1, minWidth: 0, px: 3, pt: { xs: 10, md: 4 }, pb: 8 }}>
        <Box sx={{ maxWidth: 1440 }}>
          <Outlet />
        </Box>
      </Box>
    </Box>
  )
}

function AdminNavigation({ onNavigate }: { onNavigate: () => void }) {
  const user = useCurrentUser()
  const { logout } = useAuth()
  const { t } = useTranslation('shell')

  return (
    <Box sx={{ display: 'flex', flexDirection: 'column', height: '100%' }}>
      <Toolbar sx={{ px: 2 }}>
        <BrandLockup admin />
      </Toolbar>
      <List component="nav" aria-label={t('menu.label')} sx={{ px: 1 }}>
        {ADMIN_LINKS.map((link) => (
          <ListItemButton
            key={link.to}
            component={NavLink}
            to={link.to}
            onClick={onNavigate}
            sx={{
              borderRadius: 1,
              mb: 0.5,
              color: 'text.secondary',
              borderLeft: 3,
              borderColor: 'transparent',
              '&.active': {
                bgcolor: 'primary.light',
                color: 'primary.dark',
                borderColor: 'primary.main',
                '& .MuiListItemIcon-root': { color: 'primary.dark' },
              },
            }}
          >
            <ListItemIcon sx={{ minWidth: 36, color: 'inherit' }}>
              <Icon symbol={link.icon} fontSize="small" />
            </ListItemIcon>
            <ListItemText primary={t(`nav.${link.labelKey}`)} slotProps={{ primary: { variant: 'subtitle2' } }} />
          </ListItemButton>
        ))}
      </List>
      <Box sx={{ mt: 'auto', p: 2 }}>
        <Stack spacing={1}>
          <AppearanceToggle />
          <LanguageSwitcher fullWidth />
        </Stack>
        <Divider sx={{ my: 2 }} />
        <Typography variant="subtitle2">{user.username}</Typography>
        <Typography variant="caption" sx={{ color: 'text.secondary' }}>
          {t('user.role.admin')}
        </Typography>
        <Button fullWidth variant="outlined" startIcon={<Icon symbol={LogoutIcon} />} onClick={logout} sx={{ mt: 1.5 }}>
          {t('user.signOut')}
        </Button>
      </Box>
    </Box>
  )
}

const APPEARANCE_OPTIONS: { value: ColorModePreference; icon: MaterialSymbol }[] = [
  { value: 'light', icon: LightIcon },
  { value: 'system', icon: AutoIcon },
  { value: 'dark', icon: DarkIcon },
]

function AppearanceToggle() {
  const { t } = useTranslation('shell')
  const { preference, setPreference } = useColorModeStore()
  return (
    <ToggleButtonGroup
      exclusive
      fullWidth
      size="small"
      value={preference}
      aria-label={t('appearance.label')}
      onChange={(_, value: ColorModePreference | null) => value && setPreference(value)}
    >
      {APPEARANCE_OPTIONS.map((option) => (
        <Tooltip key={option.value} title={t(`appearance.options.${option.value}`)}>
          <ToggleButton value={option.value} aria-label={t(`appearance.options.${option.value}`)}>
            <Icon symbol={option.icon} fontSize="small" />
          </ToggleButton>
        </Tooltip>
      ))}
    </ToggleButtonGroup>
  )
}
