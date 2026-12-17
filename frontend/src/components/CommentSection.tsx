import { useCallback, useEffect, useMemo, useState } from 'react';
import type { Ref } from 'react';

import Alert from '@mui/material/Alert';
import Box from '@mui/material/Box';
import Button from '@mui/material/Button';
import Card from '@mui/material/Card';
import CircularProgress from '@mui/material/CircularProgress';
import Stack from '@mui/material/Stack';
import Typography from '@mui/material/Typography';

import { getErrorMessage } from '@/api/axios';
import { deleteComment, fetchComments } from '@/api/comments';
import type { Comment } from '@/api/comments';
import CommentForm from '@/components/CommentForm';
import CommentItem from '@/components/CommentItem';
import ConfirmDialog from '@/components/ConfirmDialog';
import { useAuth } from '@/contexts/AuthContext';
import { arrangeComments, removeWithReplies } from '@/utils/comments';

type Props = {
  postId: number;
  inputRef: Ref<HTMLTextAreaElement>;
  /** コメント数（返信を含む）が分かったときと、変わったとき */
  onCountChange: (count: number) => void;
};

/** 投稿詳細画面の、コメントの一覧と入力欄（コメント機能定義書） */
export default function CommentSection({ postId, inputRef, onCountChange }: Props) {
  const { user } = useAuth();
  // 読み込みが終わるまでは null
  const [comments, setComments] = useState<Comment[] | null>(null);
  const [error, setError] = useState('');
  // 返信の入力欄を開いているコメントと、削除の確認をしているコメント
  const [replyingTo, setReplyingTo] = useState<number | null>(null);
  const [deleting, setDeleting] = useState<Comment | null>(null);
  const arranged = useMemo(() => arrangeComments(comments ?? []), [comments]);

  const load = useCallback(() => {
    // 画面を離れたあとに届いた結果は、使わない
    let active = true;
    setComments(null);
    setError('');
    fetchComments(postId)
      .then((found) => active && setComments(found))
      .catch(
        (e: unknown) =>
          active && setError(getErrorMessage(e, 'コメントの読み込みに失敗しました。再度お試しください')),
      );
    return () => {
      active = false;
    };
  }, [postId]);

  useEffect(load, [load]);

  // 投稿の「コメント 3」の数を、いつも一覧の件数と同じにする
  const count = comments?.length;
  useEffect(() => {
    if (count !== undefined) onCountChange(count);
  }, [count, onCountChange]);

  const update = (change: (before: Comment[]) => Comment[]) => setComments((before) => before && change(before));

  const handleAdded = (comment: Comment) => {
    update((before) => [...before, comment]);
    if (comment.parentCommentId !== null) setReplyingTo(null);
  };

  const handleDelete = async (target: Comment) => {
    await deleteComment(target.id);
    update((before) => removeWithReplies(before, target.id));
    setDeleting(null);
  };

  if (error) {
    return (
      <Alert
        severity="error"
        action={
          <Button color="inherit" size="small" onClick={load}>
            再読み込み
          </Button>
        }
      >
        {error}
      </Alert>
    );
  }
  if (!comments) {
    return (
      <Box sx={{ textAlign: 'center', py: 4 }}>
        <CircularProgress size={32} aria-label="コメントを読み込み中" />
      </Box>
    );
  }

  return (
    // useFlexGap が無いと、Stack がすき間のために左の余白を 0 にして、返信の字下げが消える
    <Stack spacing={1.5} useFlexGap>
      <Typography component="h2" sx={{ fontWeight: 700 }}>
        コメント ({comments.length}件)
      </Typography>
      {arranged.length === 0 && (
        <Typography color="text.secondary" align="center" sx={{ py: 2 }}>
          まだコメントがありません
        </Typography>
      )}
      {arranged.map(({ comment, depth, parent }) => (
        <CommentItem
          key={comment.id}
          comment={comment}
          depth={depth}
          parent={parent}
          mine={comment.user.id === user?.id}
          onLikeChange={(state) =>
            update((before) => before.map((c) => (c.id === comment.id ? { ...c, ...state } : c)))
          }
          onReply={() => setReplyingTo(comment.id)}
          onDelete={() => setDeleting(comment)}
        >
          {replyingTo === comment.id && (
            <Box sx={{ mt: 1 }}>
              <CommentForm
                postId={postId}
                parent={comment}
                onAdded={handleAdded}
                onCancel={() => setReplyingTo(null)}
              />
            </Box>
          )}
        </CommentItem>
      ))}
      <Card sx={{ px: 2.5, py: 2 }}>
        <CommentForm postId={postId} inputRef={inputRef} onAdded={handleAdded} />
      </Card>

      {deleting && (
        <ConfirmDialog
          lines={[
            'このコメントを削除しますか？',
            ...(comments.some((c) => c.parentCommentId === deleting.id)
              ? ['このコメントへの返信も削除されます。']
              : []),
          ]}
          okLabel="削除する"
          onConfirm={() => handleDelete(deleting)}
          onClose={() => setDeleting(null)}
        />
      )}
    </Stack>
  );
}
