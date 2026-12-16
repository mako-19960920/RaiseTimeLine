import { createTheme } from '@mui/material/styles';

/** 画面全体の見た目（Material UI のテーマ）。色や文字はプロトタイプ（prototype/style.css）に合わせる */
export const theme = createTheme({
  palette: {
    primary: { main: '#1976d2' },
    background: { default: '#f5f5f5' },
  },
  shape: { borderRadius: 8 },
  typography: {
    fontFamily: '"Segoe UI", "Hiragino Sans", "Meiryo", sans-serif',
  },
});
