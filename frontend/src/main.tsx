import CssBaseline from '@mui/material/CssBaseline';
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { Provider } from 'react-redux';
import { BrowserRouter } from 'react-router-dom';
import App from './App';
import SessionBootstrap from './app/SessionBootstrap';
import { store } from './app/store';
import ErrorBoundary from './shared/components/ErrorBoundary';
import { ThemeProvider } from '@mui/material';
import theme from './theme/theme';

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <ThemeProvider theme={theme}>
      <CssBaseline />
      <Provider store={store}>
        <BrowserRouter>
          <ErrorBoundary>
            <SessionBootstrap>
              <App />
            </SessionBootstrap>
          </ErrorBoundary>
        </BrowserRouter>
      </Provider>
    </ThemeProvider>
  </StrictMode>,
);
