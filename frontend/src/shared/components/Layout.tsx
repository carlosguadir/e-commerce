import {
  AppBar,
  Badge,
  Box,
  Button,
  Container,
  Divider,
  Drawer,
  IconButton,
  List,
  ListItemButton,
  ListItemText,
  Menu,
  MenuItem,
  SvgIcon,
  Toolbar,
  Typography,
  useMediaQuery,
  useTheme,
} from '@mui/material';
import { Suspense, useState, type MouseEvent } from 'react';
import { Outlet, useNavigate } from 'react-router-dom';
import { useAppDispatch, useAppSelector } from '../../app/hooks';
import { useLogoutMutation } from '../../features/auth/authApi';
import { clearCredentials } from '../../features/auth/authSlice';
import { selectCartCount } from '../../features/cart/cartSlice';
import PageLoader from './PageLoader';

function MenuIcon() {
  return (
    <SvgIcon>
      <path
        d="M3 6h18M3 12h18M3 18h18"
        fill="none"
        stroke="currentColor"
        strokeLinecap="round"
        strokeWidth={2}
      />
    </SvgIcon>
  );
}

function CartIcon() {
  return (
    <SvgIcon fontSize="small">
      <path
        d="M3 4h2l2.4 10.2a2 2 0 0 0 2 1.8h7.6a2 2 0 0 0 2-1.6L21 8H6M9 20a1 1 0 1 1-2 0 1 1 0 0 1 2 0Zm10 0a1 1 0 1 1-2 0 1 1 0 0 1 2 0Z"
        fill="none"
        stroke="currentColor"
        strokeLinecap="round"
        strokeLinejoin="round"
        strokeWidth={1.8}
      />
    </SvgIcon>
  );
}

function ArrowDropDownIcon() {
  return (
    <SvgIcon fontSize="small">
      <path
        d="M7 10l5 5 5-5"
        fill="none"
        stroke="currentColor"
        strokeLinecap="round"
        strokeLinejoin="round"
        strokeWidth={2}
      />
    </SvgIcon>
  );
}

function CartIconButton({ count, onClick }: { count: number; onClick: () => void }) {
  return (
    <IconButton
      color="inherit"
      aria-label={`View cart with ${count} ${count === 1 ? 'item' : 'items'}`}
      onClick={onClick}
    >
      <Badge badgeContent={count} color="warning" overlap="circular">
        <CartIcon />
      </Badge>
    </IconButton>
  );
}

export default function Layout() {
  const dispatch = useAppDispatch();
  const navigate = useNavigate();
  const theme = useTheme();
  const isCompact = useMediaQuery(theme.breakpoints.down('md'));
  const [menuOpen, setMenuOpen] = useState(false);
  const [accountMenuAnchor, setAccountMenuAnchor] = useState<HTMLElement | null>(null);
  const accountMenuOpen = Boolean(accountMenuAnchor);
  const { status, user } = useAppSelector((state) => state.auth);
  const cartCount = useAppSelector(selectCartCount);
  const [logout, { isLoading }] = useLogoutMutation();

  const handleLogout = async () => {
    try {
      await logout().unwrap();
    } catch {
      // Clear the local session even if the server call fails.
    } finally {
      dispatch(clearCredentials());
      navigate('/login', { replace: true });
    }
  };

  const goTo = (path: string) => {
    setMenuOpen(false);
    setAccountMenuAnchor(null);
    navigate(path);
  };

  const logoutFromMenu = async () => {
    setMenuOpen(false);
    setAccountMenuAnchor(null);
    await handleLogout();
  };

  const openAccountMenu = (event: MouseEvent<HTMLElement>) => {
    setAccountMenuAnchor(event.currentTarget);
  };

  const closeAccountMenu = () => {
    setAccountMenuAnchor(null);
  };

  return (
    <Box sx={{ minHeight: '100vh', bgcolor: 'grey.50' }}>
      <AppBar position="static">
        <Toolbar>
          <Typography
            variant="h6"
            component="div"
            noWrap
            sx={{ cursor: 'pointer' }}
            onClick={() => navigate('/')}
          >
            Blossom Shop
          </Typography>
          <Box sx={{ flexGrow: 1 }} />

          <Box sx={{ display: { xs: 'flex', md: 'none' }, alignItems: 'center' }}>
            <CartIconButton count={cartCount} onClick={() => goTo('/cart')} />
            <IconButton
              color="inherit"
              aria-label="Open navigation menu"
              aria-controls="mobile-navigation"
              aria-expanded={menuOpen}
              onClick={() => setMenuOpen(true)}
            >
              <MenuIcon />
            </IconButton>
          </Box>

          <Box sx={{ display: { xs: 'none', md: 'flex' }, alignItems: 'center' }}>
            <Button color="inherit" onClick={() => navigate('/products')}>
              Products
            </Button>
            <CartIconButton count={cartCount} onClick={() => navigate('/cart')} />
            {status === 'authenticated' && user ? (
              <>
                <Button
                  color="inherit"
                  id="account-menu-button"
                  aria-haspopup="menu"
                  aria-controls={accountMenuOpen ? 'account-menu' : undefined}
                  aria-expanded={accountMenuOpen}
                  onClick={openAccountMenu}
                  endIcon={<ArrowDropDownIcon />}
                >
                  <Box
                    component="span"
                    sx={{
                      maxWidth: 180,
                      overflow: 'hidden',
                      textOverflow: 'ellipsis',
                      whiteSpace: 'nowrap',
                    }}
                  >
                    {user.name}
                  </Box>
                </Button>
                <Menu
                  id="account-menu"
                  anchorEl={accountMenuAnchor}
                  open={accountMenuOpen}
                  onClose={closeAccountMenu}
                  anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}
                  transformOrigin={{ vertical: 'top', horizontal: 'right' }}
                  slotProps={{ list: { 'aria-labelledby': 'account-menu-button' } }}
                >
                  <MenuItem onClick={() => goTo('/account')}>Account</MenuItem>
                  <MenuItem onClick={logoutFromMenu} disabled={isLoading}>
                    Logout
                  </MenuItem>
                </Menu>
              </>
            ) : (
              <Button color="inherit" onClick={() => navigate('/login')}>
                Sign in
              </Button>
            )}
          </Box>
        </Toolbar>
      </AppBar>

      <Drawer
        id="mobile-navigation"
        anchor="right"
        open={isCompact && menuOpen}
        onClose={() => setMenuOpen(false)}
        slotProps={{ paper: { sx: { width: 280 } } }}
      >
        <Box role="presentation">
          <Box sx={{ px: 2, py: 2 }}>
            <Typography variant="h6">Blossom Shop</Typography>
            {status === 'authenticated' && user && (
              <Typography variant="body2" color="text.secondary" noWrap>
                {user.name}
              </Typography>
            )}
          </Box>
          <Divider />
          <List component="nav" aria-label="Main navigation">
            <ListItemButton onClick={() => goTo('/products')}>
              <ListItemText primary="Products" />
            </ListItemButton>
            <ListItemButton onClick={() => goTo('/cart')}>
              <ListItemText primary={`Cart (${cartCount})`} />
            </ListItemButton>
            <Divider component="li" sx={{ my: 1 }} />
            {status === 'authenticated' && user ? (
              <>
                <ListItemButton onClick={() => goTo('/account')}>
                  <ListItemText primary="Account" />
                </ListItemButton>
                <ListItemButton onClick={logoutFromMenu} disabled={isLoading}>
                  <ListItemText primary="Logout" />
                </ListItemButton>
              </>
            ) : (
              <ListItemButton onClick={() => goTo('/login')}>
                <ListItemText primary="Sign in" />
              </ListItemButton>
            )}
          </List>
        </Box>
      </Drawer>

      <Container maxWidth="lg" sx={{ py: 4 }}>
        <Suspense fallback={<PageLoader label="Loading page…" />}>
          <Outlet />
        </Suspense>
      </Container>
    </Box>
  );
}
