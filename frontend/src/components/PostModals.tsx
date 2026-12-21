import { deletePost } from '@/api/posts';
import type { Post } from '@/api/posts';
import ConfirmDialog from '@/components/ConfirmDialog';
import PostFormModal from '@/components/PostFormModal';
import type { PostListState } from '@/hooks/usePostList';

/** 今開いているモーダル。1つも開いていなければ null */
export type PostModal = { type: 'create' } | { type: 'edit' | 'delete'; post: Post } | null;

type Props = {
  modal: PostModal;
  /** 編集・削除したあとに、中身を変える一覧 */
  list: PostListState;
  /** 新しく投稿したあとの処理（最新から読み直す） */
  onCreated: () => void;
  onClose: () => void;
};

/** 投稿の作成・編集のモーダルと、削除の確認（タイムラインと、自分のプロフィール画面で共通） */
export default function PostModals({ modal, list, onCreated, onClose }: Props) {
  if (!modal) return null;

  if (modal.type === 'create') {
    const handleCreated = () => {
      onClose();
      onCreated();
    };
    return <PostFormModal onSaved={handleCreated} onClose={onClose} />;
  }

  const { post } = modal;
  if (modal.type === 'edit') {
    const handleUpdated = (updated: Post) => {
      list.update(updated.id, updated);
      onClose();
    };
    return <PostFormModal post={post} onSaved={handleUpdated} onClose={onClose} />;
  }

  const handleDelete = async () => {
    await deletePost(post.id);
    list.remove(post.id);
    onClose();
  };
  return (
    <ConfirmDialog
      lines={['この投稿を削除しますか？', '削除した投稿は元に戻せません。']}
      okLabel="削除する"
      onConfirm={handleDelete}
      onClose={onClose}
    />
  );
}
