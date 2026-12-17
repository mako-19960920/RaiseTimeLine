import { useEffect, useRef, useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';

import Alert from '@mui/material/Alert';
import Box from '@mui/material/Box';
import Button from '@mui/material/Button';
import Dialog from '@mui/material/Dialog';
import DialogActions from '@mui/material/DialogActions';
import DialogContent from '@mui/material/DialogContent';
import FormHelperText from '@mui/material/FormHelperText';
import Stack from '@mui/material/Stack';
import TextField from '@mui/material/TextField';
import Typography from '@mui/material/Typography';

import { getErrorMessage } from '@/api/axios';
import { createPost, updatePost } from '@/api/posts';
import type { Post } from '@/api/posts';
import ModalTitle from '@/components/ModalTitle';
import { charCount, IMAGE_TYPES, MAX_POST_CONTENT, validateImage, validatePostContent } from '@/utils/validation';

type Props = {
  /** 編集する投稿。新しく投稿するときは渡さない */
  post?: Post;
  /** 保存できたときに、保存した投稿を渡す */
  onSaved: (post: Post) => void;
  onClose: () => void;
};

/** 投稿作成/編集モーダル（画面設計書 2.5）。表示したいときだけ、親の画面が置く */
export default function PostFormModal({ post, onSaved, onClose }: Props) {
  const [content, setContent] = useState(post?.content ?? '');
  const [touched, setTouched] = useState(false);
  // 新しく選んだ画像と、編集する投稿に付いていた画像を残すか
  const [file, setFile] = useState<File | null>(null);
  const [keepsImage, setKeepsImage] = useState(true);
  const [imageError, setImageError] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const fileInput = useRef<HTMLInputElement>(null);

  const fileUrl = useObjectUrl(file);
  const previewUrl = file ? fileUrl : keepsImage ? (post?.imageUrl ?? null) : null;
  const remaining = MAX_POST_CONTENT - charCount(content);
  const contentError = validatePostContent(content);

  const handleFileChange = (event: ChangeEvent<HTMLInputElement>) => {
    const selected = event.target.files?.[0];
    // 同じファイルをもう一度選んでも、変更として受け取れるようにする
    event.target.value = '';
    if (!selected) return;
    // 形式や大きさが合わない画像は、送らずにここで断る（前に選んだ画像はそのまま残す）
    const message = validateImage(selected);
    setImageError(message);
    if (!message) setFile(selected);
  };

  const handleRemoveImage = () => {
    setFile(null);
    setKeepsImage(false);
    setImageError('');
  };

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setTouched(true);
    setError('');
    if (contentError) return;

    setSubmitting(true);
    try {
      const input = { content, image: file };
      onSaved(post ? await updatePost(post.id, { ...input, removeImage: !keepsImage }) : await createPost(input));
    } catch (e) {
      setError(getErrorMessage(e, '投稿に失敗しました。再度お試しください'));
      setSubmitting(false);
    }
  };

  return (
    <Dialog
      open
      fullWidth
      maxWidth="sm"
      aria-labelledby="post-modal-title"
      onClose={(_, reason) => {
        // 書きかけの文章を消してしまわないよう、外側を押しただけでは閉じない
        if (reason !== 'backdropClick' && !submitting) onClose();
      }}
    >
      <ModalTitle
        id="post-modal-title"
        title={post ? '投稿を編集' : '投稿する'}
        disabled={submitting}
        onClose={onClose}
      />
      <Box component="form" noValidate onSubmit={handleSubmit}>
        <DialogContent sx={{ pt: 0.5 }}>
          {error && (
            <Alert severity="error" sx={{ mb: 2 }}>
              {error}
            </Alert>
          )}
          <TextField
            fullWidth
            multiline
            autoFocus
            minRows={5}
            maxRows={12}
            placeholder="テキストを入力..."
            value={content}
            onChange={(e) => {
              setContent(e.target.value);
              setTouched(true);
            }}
            error={touched && contentError !== ''}
            slotProps={{ htmlInput: { 'aria-label': '投稿テキスト' } }}
          />
          <Stack direction="row" spacing={2} sx={{ justifyContent: 'space-between', mt: 0.5 }}>
            <FormHelperText error>{touched && contentError}</FormHelperText>
            <Typography
              variant="body2"
              color={remaining < 0 ? 'error' : 'text.secondary'}
              sx={{ flexShrink: 0, fontWeight: remaining < 0 ? 700 : 400 }}
            >
              残り {remaining}文字
            </Typography>
          </Stack>

          {previewUrl && (
            <Stack direction="row" spacing={1.5} sx={{ alignItems: 'flex-end', mt: 1 }}>
              <Box
                component="img"
                src={previewUrl}
                alt="添付画像のプレビュー"
                sx={{ maxWidth: 240, maxHeight: 180, border: 1, borderColor: 'divider', borderRadius: 1 }}
              />
              <Button size="small" variant="outlined" disabled={submitting} onClick={handleRemoveImage}>
                画像を削除
              </Button>
            </Stack>
          )}
          {imageError && <FormHelperText error>{imageError}</FormHelperText>}
        </DialogContent>
        <DialogActions sx={{ justifyContent: 'space-between', px: 3, pb: 2.5 }}>
          <Button variant="outlined" disabled={submitting} onClick={() => fileInput.current?.click()}>
            {previewUrl ? '画像を変更' : '画像添付'}
          </Button>
          <input ref={fileInput} type="file" accept={IMAGE_TYPES.join(',')} hidden onChange={handleFileChange} />
          <Button type="submit" variant="contained" disabled={submitting}>
            {post ? '保存する' : '投稿する'}
          </Button>
        </DialogActions>
      </Box>
    </Dialog>
  );
}

/** 選んだファイルを <img> で表示するための、一時的な URL を作る。使い終わったら片付ける */
function useObjectUrl(file: File | null): string | null {
  const [url, setUrl] = useState<string | null>(null);
  useEffect(() => {
    if (!file) {
      setUrl(null);
      return;
    }
    const created = URL.createObjectURL(file);
    setUrl(created);
    return () => URL.revokeObjectURL(created);
  }, [file]);
  return url;
}
