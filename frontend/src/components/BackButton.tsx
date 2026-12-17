import { useNavigate } from 'react-router';

import Button from '@mui/material/Button';

/** 「← 戻る」。1つ前の画面へ戻る */
export default function BackButton() {
  const navigate = useNavigate();

  const handleClick = () => {
    // idx は、React Router が付ける「このアプリで何番目に開いた画面か」の番号。
    // 0（URL を直接開いた）なら、戻るとアプリの外へ出てしまうので、タイムラインへ移る
    const { idx = 0 } = (window.history.state ?? {}) as { idx?: number };
    if (idx === 0) navigate('/');
    else navigate(-1);
  };

  return (
    <Button size="small" onClick={handleClick} sx={{ ml: -0.5, flexShrink: 0 }}>
      ← 戻る
    </Button>
  );
}
