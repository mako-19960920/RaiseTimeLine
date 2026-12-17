import { useCallback, useState } from 'react';
import { useSearchParams } from 'react-router';

import Button from '@mui/material/Button';
import Card from '@mui/material/Card';
import Stack from '@mui/material/Stack';
import Tab from '@mui/material/Tab';
import Tabs from '@mui/material/Tabs';

import { deletePost, fetchTimeline } from '@/api/posts';
import type { Post, TimelineTab } from '@/api/posts';
import ConfirmDialog from '@/components/ConfirmDialog';
import PostFormModal from '@/components/PostFormModal';
import PostList from '@/components/PostList';
import { useAuth } from '@/contexts/AuthContext';
import { usePostList } from '@/hooks/usePostList';

const EMPTY_MESSAGES: Record<TimelineTab, string> = {
  all: 'まだ投稿がありません',
  following: 'フォロー中のユーザーの投稿がありません。ユーザーをフォローしてみましょう',
};

/** 今開いているモーダル。1つも開いていなければ null */
type Modal = { type: 'create' } | { type: 'edit' | 'delete'; post: Post };

/** タイムライン画面（画面設計書 2.4）。投稿を新しい順に表示する。「全体」と「フォロー中」をタブで切り替える */
export default function TimelinePage() {
  const { user } = useAuth();
  // 選んだタブは URL に入れる（/?tab=following）。投稿詳細などから戻ったときも、同じタブが開く
  const [searchParams, setSearchParams] = useSearchParams();
  const tab: TimelineTab = searchParams.get('tab') === 'following' ? 'following' : 'all';
  const list = usePostList(useCallback((beforeId?: number) => fetchTimeline(tab, beforeId), [tab]));
  const [modal, setModal] = useState<Modal | null>(null);

  const closeModal = () => setModal(null);

  /** 投稿したあとは、その間に増えたほかの人の投稿も出るよう、最新から読み直す */
  const handleCreated = () => {
    closeModal();
    window.scrollTo(0, 0);
    void list.load();
  };

  const handleUpdated = (updated: Post) => {
    list.update(updated.id, updated);
    closeModal();
  };

  const handleDelete = async (target: Post) => {
    await deletePost(target.id);
    list.remove(target.id);
    closeModal();
    // 表示していた投稿が全部無くなっても、続きがあれば読み直す
    if (list.posts.length === 1 && list.hasMore) void list.load();
  };

  return (
    <Stack spacing={2}>
      <Card sx={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', px: 2.5, py: 1 }}>
        <Tabs
          value={tab}
          onChange={(_, next: TimelineTab) => setSearchParams(next === 'all' ? {} : { tab: next }, { replace: true })}
          aria-label="タイムラインの切り替え"
        >
          <Tab value="all" label="全体" />
          <Tab value="following" label="フォロー中" />
        </Tabs>
        <Button variant="contained" onClick={() => setModal({ type: 'create' })}>
          + 投稿する
        </Button>
      </Card>

      <PostList
        list={list}
        emptyMessage={EMPTY_MESSAGES[tab]}
        isEditable={(post) => post.user.id === user?.id}
        onEdit={(post) => setModal({ type: 'edit', post })}
        onDelete={(post) => setModal({ type: 'delete', post })}
      />

      {modal?.type === 'create' && <PostFormModal onSaved={handleCreated} onClose={closeModal} />}
      {modal?.type === 'edit' && <PostFormModal post={modal.post} onSaved={handleUpdated} onClose={closeModal} />}
      {modal?.type === 'delete' && (
        <ConfirmDialog
          lines={['この投稿を削除しますか？', '削除した投稿は元に戻せません。']}
          okLabel="削除する"
          onConfirm={() => handleDelete(modal.post)}
          onClose={closeModal}
        />
      )}
    </Stack>
  );
}
