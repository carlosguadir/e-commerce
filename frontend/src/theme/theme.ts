import { createTheme, alpha, Shadows } from '@mui/material/styles';

const ink = '#0F172A';

const theme = createTheme({
  palette: {
    mode: 'light',
    primary: { main: '#2563EB', light: '#60A5FA', dark: '#1D4ED8', contrastText: '#FFFFFF' },
    secondary: { main: '#0F172A', light: '#334155', dark: '#020617', contrastText: '#FFFFFF' },
    success: { main: '#16A34A' },   // delivered / in stock
    warning: { main: '#D97706' },   // pending / low stock
    error: { main: '#DC2626' },     // refunded / out of stock
    info: { main: '#0284C7' },      // shipped
    background: { default: '#F8FAFC', paper: '#FFFFFF' },
    text: { primary: ink, secondary: '#475569' },
    divider: alpha(ink, 0.12),
  },
  shape: { borderRadius: 16 },
  typography: {
    fontFamily: '"Inter", "Nunito", sans-serif',
    h4: { fontWeight: 600 },
    h6: { fontWeight: 600 },
    button: { textTransform: 'none', fontWeight: 600 },
  },
  shadows: [
    'none',
    `0 2px 8px ${alpha(ink, 0.06)}`,
    `0 4px 16px ${alpha(ink, 0.08)}`,
    ...Array(22).fill(`0 8px 24px ${alpha(ink, 0.10)}`),
  ] as Shadows,
  components: {
    MuiCard: {
      defaultProps: { elevation: 0 },
      styleOverrides: {
        root: { boxShadow: `0 4px 16px ${alpha(ink, 0.06)}` },
      },
    },
    MuiButton: {
      defaultProps: { disableElevation: true },
      styleOverrides: { root: { borderRadius: 12, padding: '8px 18px' } },
    },
    MuiChip: {
      styleOverrides: {
        root: { borderRadius: 10, fontWeight: 600 },
        colorSuccess: { backgroundColor: alpha('#16A34A', 0.12), color: '#15803D' },
        colorWarning: { backgroundColor: alpha('#D97706', 0.14), color: '#B45309' },
        colorError:   { backgroundColor: alpha('#DC2626', 0.12), color: '#B91C1C' },
        colorInfo:    { backgroundColor: alpha('#0284C7', 0.12), color: '#0369A1' },
      },
    },
    MuiTableCell: {
      styleOverrides: {
        head: { color: '#475569', fontWeight: 600, borderBottom: 'none' },
        root: { borderColor: alpha(ink, 0.06) },
      },
    },
    MuiOutlinedInput: {
      styleOverrides: {
        root: { borderRadius: 12, backgroundColor: '#FFFFFF' },
        notchedOutline: { borderColor: alpha(ink, 0.2) },
      },
    },
    MuiDrawer: {
      styleOverrides: { paper: { borderRight: 'none', boxShadow: `4px 0 24px ${alpha(ink, 0.05)}` } },
    },
  },
});

export default theme;