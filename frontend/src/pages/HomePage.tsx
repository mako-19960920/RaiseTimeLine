import Card from '@mui/material/Card';
import Typography from '@mui/material/Typography';

import { useAuth } from '@/contexts/AuthContext';

/** ログインした先の仮の画面。タイムライン画面を作るときに置き換える */
export default function HomePage() {
  const { user } = useAuth();

  return (
    <Card sx={{ p: 4, textAlign: 'center' }}>
      <Typography component="h1" variant="h4" gutterBottom>
        Hello World
      </Typography>
      <Typography>@{user?.username} さん、ログインしています。</Typography>
    </Card>
  );
}
