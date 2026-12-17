import { useState } from 'react';
import type { FormEvent, Ref } from 'react';

import Button from '@mui/material/Button';
import FormHelperText from '@mui/material/FormHelperText';
import Stack from '@mui/material/Stack';
import TextField from '@mui/material/TextField';
import Typography from '@mui/material/Typography';

import { getErrorMessage } from '@/api/axios';
import { createComment } from '@/api/comments';
import type { Comment } from '@/api/comments';
import { charCount, MAX_COMMENT, validateComment } from '@/utils/validation';

type Props = {
  postId: number;
  /** 返信先のコメント。投稿へのコメントのときは渡さない */
  parent?: Comment;
  inputRef?: Ref<HTMLTextAreaElement>;
  /** 保存できたときに、保存したコメントを渡す */
  onAdded: (comment: Comment) => void;
  /** 返信をやめるとき */
  onCancel?: () => void;
};

/** コメント・返信の入力欄（コメント機能定義書 2.1・2.2） */
export default function CommentForm({ postId, parent, inputRef, onAdded, onCancel }: Props) {
  const [content, setContent] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const remaining = MAX_COMMENT - charCount(content);

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    const message = validateComment(content);
    setError(message);
    if (message) return;

    setSubmitting(true);
    try {
      onAdded(await createComment(postId, content, parent?.id));
      setContent('');
    } catch (e) {
      setError(getErrorMessage(e, 'コメントに失敗しました。再度お試しください'));
    }
    setSubmitting(false);
  };

  const submitButton = (
    <Button type="submit" variant="contained" size={parent ? 'small' : 'medium'} disabled={submitting}>
      {parent ? '返信する' : '送信'}
    </Button>
  );

  return (
    <form noValidate onSubmit={handleSubmit}>
      {parent && (
        <Typography variant="body2" color="text.secondary" sx={{ mb: 0.5 }}>
          @{parent.user.username} さんに返信
        </Typography>
      )}
      <Stack direction="row" spacing={1.5} sx={{ alignItems: 'flex-end' }}>
        <TextField
          fullWidth
          multiline
          minRows={2}
          maxRows={8}
          size="small"
          // 返信の入力欄を開いたら、すぐに入力できるようにする
          autoFocus={parent !== undefined}
          inputRef={inputRef}
          placeholder={parent ? '返信を入力...' : 'コメントを入力...'}
          value={content}
          onChange={(e) => {
            setContent(e.target.value);
            // 入力し直したら、前のエラーを消す（もう一度送信したときに確かめ直す）
            setError('');
          }}
          error={error !== '' || remaining < 0}
          slotProps={{ htmlInput: { 'aria-label': parent ? '返信' : 'コメント' } }}
        />
        {!parent && submitButton}
      </Stack>
      <Stack direction="row" spacing={2} sx={{ justifyContent: 'space-between', mt: 0.5 }}>
        <FormHelperText error>{error}</FormHelperText>
        <Typography
          variant="body2"
          color={remaining < 0 ? 'error' : 'text.secondary'}
          sx={{ flexShrink: 0, fontWeight: remaining < 0 ? 700 : 400 }}
        >
          残り {remaining}文字
        </Typography>
      </Stack>
      {parent && (
        <Stack direction="row" spacing={1} sx={{ justifyContent: 'flex-end', mt: 1 }}>
          <Button size="small" variant="outlined" disabled={submitting} onClick={onCancel}>
            キャンセル
          </Button>
          {submitButton}
        </Stack>
      )}
    </form>
  );
}
