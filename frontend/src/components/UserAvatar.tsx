import Avatar from '@mui/material/Avatar';

import type { Post } from '@/api/posts';

const COLORS = ['#fb8c00', '#8e24aa', '#00897b', '#5e35b1', '#3949ab', '#6d4c41'];

/** ユーザーのアイコン。画像が無ければ、色付きの丸に、表示名の最初の1文字を出す（色はユーザーごとに決まる） */
export default function UserAvatar({ user }: { user: Post['user'] }) {
  return (
    <Avatar
      src={user.iconImageUrl ?? undefined}
      alt=""
      sx={{ width: 44, height: 44, fontWeight: 700, bgcolor: COLORS[user.id % COLORS.length] }}
    >
      {[...user.displayName][0]}
    </Avatar>
  );
}
