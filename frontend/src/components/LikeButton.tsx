import { useState } from 'react';

import Button from '@mui/material/Button';

import { getErrorMessage } from '@/api/axios';
import type { LikeState } from '@/api/likes';
import { HeartIcon, HeartOutlineIcon } from '@/components/icons';
import { useShowError } from '@/contexts/NoticeContext';

type Props = LikeState & {
  /** いいねする（false なら取り消す）API を呼び、そのあとの状態を返す */
  onToggle: (liked: boolean) => Promise<LikeState>;
  /** 状態が変わったときに、新しい状態を渡す */
  onChange: (state: LikeState) => void;
};

/** いいねボタンといいね数。押すたびに、いいねと取り消しが入れ替わる（いいね機能定義書 2.1〜2.3） */
export default function LikeButton({ likeCount, liked, onToggle, onChange }: Props) {
  const showError = useShowError();
  const [submitting, setSubmitting] = useState(false);

  const handleClick = async () => {
    // 返事を待っている間にもう一度押しても、重ねて送らない
    if (submitting) return;
    setSubmitting(true);
    try {
      onChange(await onToggle(!liked));
    } catch (e) {
      showError(getErrorMessage(e));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Button
      size="small"
      aria-pressed={liked}
      title={liked ? 'いいねを取り消す' : 'いいね'}
      startIcon={liked ? <HeartIcon /> : <HeartOutlineIcon />}
      onClick={handleClick}
      sx={{ px: 1, color: liked ? 'error.main' : 'text.secondary' }}
    >
      いいね {likeCount}
    </Button>
  );
}
