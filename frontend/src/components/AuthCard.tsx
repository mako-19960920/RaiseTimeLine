import type { ReactNode } from 'react';

import Card from '@mui/material/Card';
import Typography from '@mui/material/Typography';

/** ログイン画面とユーザー登録画面で共通の、中央のカードとタイトル */
export default function AuthCard({ children }: { children: ReactNode }) {
  return (
    <Card sx={{ maxWidth: 420, mx: 'auto', mt: 4, px: 4, py: 3.5 }}>
      <Typography component="h1" variant="h5" color="primary" align="center" sx={{ fontWeight: 700, mb: 3 }}>
        RaiseTimeLine
      </Typography>
      {children}
    </Card>
  );
}
