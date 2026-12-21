import { memo } from 'react';
import type { ReactNode } from 'react';

import Button from '@mui/material/Button';
import Card from '@mui/material/Card';
import Stack from '@mui/material/Stack';
import Typography from '@mui/material/Typography';

import type { Comment } from '@/api/comments';
import { setCommentLike } from '@/api/likes';
import type { LikeState } from '@/api/likes';
import AuthorHeader from '@/components/AuthorHeader';
import LikeButton from '@/components/LikeButton';
import { formatDate } from '@/utils/format';

/** 字下げは3段まで（コメント機能定義書 2.2） */
const MAX_INDENT = 3;

type Props = {
  comment: Comment;
  /** 返信の深さ。投稿へのコメントが 0、その返信が 1 */
  depth: number;
  /** 返信先のコメント。投稿へのコメントのときは渡さない */
  parent?: Comment;
  /** 自分のコメントか（削除のボタンを出す） */
  mine: boolean;
  onLikeChange: (commentId: number, state: LikeState) => void;
  onReply: (commentId: number) => void;
  onDelete: (comment: Comment) => void;
  /** 下に出すもの（返信の入力欄） */
  children?: ReactNode;
};

/**
 * コメント・返信の1件（画面設計書 2.6）。
 * PostCard と同じく、memo を付けて、変わった1件だけを描き直す。関数は、画面を描くたびに作り直さないものを渡す
 */
export default memo(function CommentItem({
  comment,
  depth,
  parent,
  mine,
  onLikeChange,
  onReply,
  onDelete,
  children,
}: Props) {
  return (
    <Card component="article" sx={{ px: 2.5, py: 1.5, ml: Math.min(depth, MAX_INDENT) * 4 }}>
      <AuthorHeader user={comment.user} avatarSize={36}>
        <Typography variant="body2" color="text.secondary" noWrap sx={{ flexShrink: 0 }}>
          {formatDate(comment.createdAt)}
        </Typography>
      </AuthorHeader>
      <Typography sx={{ my: 1, whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>
        {/* 字下げが3段で止まると、だれへの返信か分からなくなるので、返信先のユーザー名を付ける */}
        {parent && depth > MAX_INDENT && (
          <Typography component="span" color="primary">
            @{parent.user.username}{' '}
          </Typography>
        )}
        {comment.content}
      </Typography>
      <Stack direction="row" spacing={1} useFlexGap>
        <LikeButton
          likeCount={comment.likeCount}
          liked={comment.liked}
          onToggle={(liked) => setCommentLike(comment.id, liked)}
          onChange={(state) => onLikeChange(comment.id, state)}
        />
        <Button size="small" onClick={() => onReply(comment.id)}>
          返信
        </Button>
        {mine && (
          <Button size="small" color="error" onClick={() => onDelete(comment)} sx={{ ml: 'auto' }}>
            削除
          </Button>
        )}
      </Stack>
      {children}
    </Card>
  );
});
