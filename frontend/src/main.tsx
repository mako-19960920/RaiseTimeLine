import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router';

import CssBaseline from '@mui/material/CssBaseline';
import { ThemeProvider } from '@mui/material/styles';

import App from '@/App';
import { AuthProvider } from '@/contexts/AuthContext';
import { NoticeProvider } from '@/contexts/NoticeContext';
import { theme } from '@/theme';

// index.html の <div id="root"> の中に、画面を表示する
createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <ThemeProvider theme={theme}>
      <CssBaseline />
      <BrowserRouter>
        <AuthProvider>
          <NoticeProvider>
            <App />
          </NoticeProvider>
        </AuthProvider>
      </BrowserRouter>
    </ThemeProvider>
  </StrictMode>,
);
