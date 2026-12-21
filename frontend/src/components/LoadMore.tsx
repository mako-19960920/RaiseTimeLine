import Alert from '@mui/material/Alert';
import Box from '@mui/material/Box';
import Button from '@mui/material/Button';
import CircularProgress from '@mui/material/CircularProgress';

type Props = {
  loading: boolean;
  /** 読み込みのエラー。無ければ空の文字列 */
  error: string;
  /** 続きがあるか */
  hasMore: boolean;
  /** 続きを読む。エラーのときの「再読み込み」でも、同じ処理をやり直す */
  onLoad: () => void;
};

/** ユーザーの一覧の下に、エラー・読み込み中・「もっと見る」のどれか1つを出す（フォロー/フォロワー一覧と、ユーザー検索で共通） */
export default function LoadMore({ loading, error, hasMore, onLoad }: Props) {
  if (error) {
    return (
      <Alert
        severity="error"
        action={
          <Button color="inherit" size="small" onClick={onLoad}>
            再読み込み
          </Button>
        }
      >
        {error}
      </Alert>
    );
  }
  if (!loading && !hasMore) return null;
  return (
    <Box sx={{ textAlign: 'center' }}>
      {loading ? (
        <CircularProgress size={32} aria-label="読み込み中" />
      ) : (
        <Button variant="outlined" onClick={onLoad}>
          もっと見る
        </Button>
      )}
    </Box>
  );
}
