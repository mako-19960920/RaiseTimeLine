import { Link as RouterLink } from 'react-router';

import AppBar from '@mui/material/AppBar';
import Box from '@mui/material/Box';
import Button from '@mui/material/Button';
import Container from '@mui/material/Container';
import IconButton from '@mui/material/IconButton';
import Toolbar from '@mui/material/Toolbar';
import Typography from '@mui/material/Typography';

import { SearchIcon } from '@/components/icons';
import { useAuth } from '@/contexts/AuthContext';

/** 共通ヘッダー（画面設計書 2.1）。ログイン画面とユーザー登録画面では、ロゴだけを表示する */
export default function Header() {
  const { user, logout } = useAuth();

  return (
    <AppBar position="sticky">
      <Container maxWidth="sm">
        <Toolbar disableGutters sx={{ justifyContent: 'space-between' }}>
          {user ? (
            <Typography
              component={RouterLink}
              to="/"
              variant="h6"
              sx={{ color: 'inherit', fontWeight: 700, textDecoration: 'none' }}
            >
              RaiseTL
            </Typography>
          ) : (
            <Typography component="span" variant="h6" sx={{ fontWeight: 700 }}>
              RaiseTL
            </Typography>
          )}
          {user && (
            <Box>
              <IconButton
                color="inherit"
                component={RouterLink}
                to="/search"
                aria-label="ユーザー検索"
                title="ユーザー検索"
              >
                <SearchIcon />
              </IconButton>
              <Button color="inherit" component={RouterLink} to={`/users/${user.username}`}>
                プロフィール
              </Button>
              <Button color="inherit" onClick={logout}>
                ログアウト
              </Button>
            </Box>
          )}
        </Toolbar>
      </Container>
    </AppBar>
  );
}
