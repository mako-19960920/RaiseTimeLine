/** 投稿やコメントを書いた人の情報 */
export type UserSummary = {
  id: number;
  username: string;
  displayName: string;
  /** アイコン画像の URL。無ければ null */
  iconImageUrl: string | null;
};
