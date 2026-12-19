import Box from '@mui/material/Box';
import Button from '@mui/material/Button';

type Props = {
  /** 新しい投稿の数。0 なら何も出さない */
  count: number;
  /** 押したとき（最新から読み直す） */
  onClick: () => void;
};

/**
 * 「N件の新しい投稿があります」のお知らせ（タイムライン画面）。押すと、タイムラインの最新を読み直す。
 * 下まで読んでいても見えるよう、ヘッダーの下に浮かせる。
 * 高さを0にして（下の余白も打ち消して）、出たり消えたりしても投稿の位置がずれないようにする。
 * ボタンは箱の高さ（0）に合わせず、本来の高さで、一番上の投稿に重ねて出す（alignItems: 'flex-start'）。
 */
export default function NewPostsBanner({ count, onClick }: Props) {
  return (
    <Box
      sx={{
        position: 'sticky',
        top: 76,
        zIndex: 1,
        height: 0,
        mb: -2,
        display: 'flex',
        alignItems: 'flex-start',
        justifyContent: 'center',
      }}
    >
      {count > 0 && (
        <Button variant="contained" size="small" onClick={onClick} sx={{ borderRadius: 999, boxShadow: 3 }}>
          ↑ {count}件の新しい投稿があります
        </Button>
      )}
    </Box>
  );
}
