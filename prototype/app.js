// RaiseTimeLine プロトタイプ（Mock）の画面遷移・インタラクション
// DB や API は使わず、下のダミーデータ（メモリ上）を読み書きする。再読み込みすると最初の状態に戻る。
// 利用者が入力した文字は、必ず textContent で表示し、HTML として解釈しない（XSS 対策。要件定義書 3.4）。

'use strict';

// ===== 決まり（機能定義書の「4. バリデーションルール」） =====
const MAX_TEXT = 280; // 投稿・コメント
const MAX_DISPLAY_NAME = 50;
const MAX_BIO = 160;
const MAX_EMAIL = 255;
const MAX_PASSWORD_BYTES = 72; // 半角は1文字1バイト、全角は1文字3バイトと数える
const MAX_IMAGE_BYTES = 5 * 1024 * 1024; // 5MB
const IMAGE_TYPES = ['image/jpeg', 'image/png'];
const USERNAME_PATTERN = /^[A-Za-z0-9_]{2,30}$/;
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const PAGE_SIZE = 20; // タイムラインは20件ずつ（要件定義書 3.2）
const RECOMMEND_LIMIT = 10;

// ===== ダミーデータ =====

// ダミーの投稿画像（外部の画像を使わないよう、SVG をその場で作る）
function sampleImage(label, from, to) {
  const svg =
    '<svg xmlns="http://www.w3.org/2000/svg" width="600" height="320" viewBox="0 0 600 320">' +
    '<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1">' +
    `<stop offset="0" stop-color="${from}"/><stop offset="1" stop-color="${to}"/>` +
    '</linearGradient></defs>' +
    '<rect width="600" height="320" fill="url(#g)"/>' +
    `<text x="300" y="172" font-size="34" font-family="sans-serif" fill="#ffffff" text-anchor="middle">${label}</text>` +
    '</svg>';
  return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg);
}

// パスワードは、モックなので平文で持つ（本番では BCrypt でハッシュ化して保存する）
const db = {
  users: [
    { id: 1, email: 'demo@example.com', password: 'password123', username: 'raise_taro', displayName: 'レイズ太郎', bio: 'RaiseTech で Web アプリを勉強中です。毎日少しずつ投稿します。', iconUrl: null, color: '#1976d2', createdAt: '2026-11-01T10:00' },
    { id: 2, email: 'hanako@example.com', password: 'password123', username: 'hanako_dev', displayName: '花子', bio: 'フロントエンドが好きです。React を勉強しています。', iconUrl: null, color: '#e91e63', createdAt: '2026-11-05T10:00' },
    { id: 3, email: 'jiro@example.com', password: 'password123', username: 'jiro_123', displayName: '次郎', bio: 'Java と Spring Boot を勉強中。', iconUrl: null, color: '#43a047', createdAt: '2026-11-10T10:00' },
  ],
  posts: [
    { id: 1, userId: 2, content: 'タイムラインのプロトタイプができました！\n画像も1枚添付できます。', imageUrl: sampleImage('はじめての画像投稿', '#42a5f5', '#7e57c2'), createdAt: '2026-12-11T12:00', edited: false },
    { id: 2, userId: 1, content: 'RaiseTimeLine の要件定義書を書き終えました。次は画面設計です。', imageUrl: null, createdAt: '2026-12-11T11:00', edited: false },
    { id: 3, userId: 3, content: 'Spring Boot 4 の新しい機能を調べています。', imageUrl: null, createdAt: '2026-12-10T21:30', edited: false },
    { id: 4, userId: 1, content: '今日の勉強メモ：\n・HTML と CSS でモックを作る\n・JavaScript で画面を切り替える', imageUrl: sampleImage('勉強メモ', '#66bb6a', '#26a69a'), createdAt: '2026-12-10T18:15', edited: true },
    { id: 5, userId: 2, content: 'おはようございます。今日も一日がんばりましょう。', imageUrl: null, createdAt: '2026-12-09T09:00', edited: false },
  ],
  // parentId が null なら投稿へのコメント、数字なら返信先のコメントの id
  comments: [
    { id: 1, postId: 1, userId: 3, parentId: null, content: '画像つきの投稿、いいですね！', createdAt: '2026-12-11T12:30' },
    { id: 2, postId: 1, userId: 1, parentId: 1, content: 'ありがとうございます。CSS で角を丸くしました。', createdAt: '2026-12-11T12:35' },
    { id: 3, postId: 1, userId: 2, parentId: 2, content: 'プレビューもきれいに出ていますね。', createdAt: '2026-12-11T12:40' },
    { id: 4, postId: 1, userId: 3, parentId: 3, content: '次はコメントの返信も試してみます。', createdAt: '2026-12-11T12:45' },
    { id: 5, postId: 1, userId: 2, parentId: 4, content: '4段目より深い返信は、3段目と同じ位置に「@返信先」を付けて表示されます。', createdAt: '2026-12-11T12:50' },
    { id: 6, postId: 1, userId: 1, parentId: null, content: '私も画像を付けて投稿してみます。', createdAt: '2026-12-11T13:00' },
    { id: 7, postId: 2, userId: 2, parentId: null, content: '要件定義おつかれさまです！', createdAt: '2026-12-11T11:20' },
    { id: 8, postId: 2, userId: 1, parentId: 7, content: 'ありがとうございます！', createdAt: '2026-12-11T11:30' },
  ],
  likes: [
    { userId: 2, postId: 2 },
    { userId: 3, postId: 2 },
    { userId: 1, postId: 1 },
    { userId: 3, postId: 1 },
    { userId: 2, postId: 4 },
    { userId: 1, postId: 3 },
  ],
  // コメント（返信を含む）へのいいね
  commentLikes: [
    { userId: 2, commentId: 1 },
    { userId: 1, commentId: 1 },
    { userId: 3, commentId: 2 },
    { userId: 2, commentId: 6 },
  ],
  follows: [
    { followerId: 1, followingId: 2 },
    { followerId: 2, followingId: 1 },
    { followerId: 3, followingId: 1 },
    { followerId: 3, followingId: 2 },
  ],
};

let lastId = 100; // 新しく作るデータの id
const newId = () => ++lastId;
const AVATAR_COLORS = ['#fb8c00', '#8e24aa', '#00897b', '#5e35b1', '#c0ca33', '#6d4c41'];

// ===== 画面の状態 =====
const state = {
  currentUserId: null, // ログイン中のユーザー（null なら未ログイン）
  screen: null,
  params: {},
  history: [], // [← 戻る] で戻る先
  timelineTab: 'all',
  timelineLimit: PAGE_SIZE,
  postModal: { mode: 'create', postId: null, image: null },
  replyTo: null, // 返信の入力欄を開いているコメントの id
  editAvatar: null, // プロフィール編集中のアイコン画像
  registerTouched: new Set(), // 入力した登録フォームの欄（リアルタイムバリデーション用）
  confirmHandler: null,
};

// ===== 小さな道具 =====
const $ = (id) => document.getElementById(id);

// 要素を作る。text は textContent で入れるので、HTML として解釈されない
function el(tag, props = {}, children = []) {
  const node = document.createElement(tag);
  for (const [key, value] of Object.entries(props)) {
    if (value === undefined || value === null || value === false) continue;
    if (key === 'className') node.className = value;
    else if (key === 'text') node.textContent = value;
    else if (key.startsWith('on')) node.addEventListener(key.slice(2).toLowerCase(), value);
    else node.setAttribute(key, value === true ? '' : value);
  }
  for (const child of [].concat(children)) {
    if (child === null || child === undefined || child === false) continue;
    node.append(child instanceof Node ? child : document.createTextNode(String(child)));
  }
  return node;
}

// 固定のアイコン（SVG）。利用者の入力は入らないので innerHTML で作ってよい
function svgIcon(path) {
  const span = document.createElement('span');
  span.innerHTML = `<svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true"><path fill="currentColor" d="${path}"/></svg>`;
  return span.firstChild;
}
const ICON_HEART = 'M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z';
const ICON_HEART_OUTLINE = 'M16.5 3c-1.74 0-3.41.81-4.5 2.09C10.91 3.81 9.24 3 7.5 3 4.42 3 2 5.42 2 8.5c0 3.78 3.4 6.86 8.55 11.54L12 21.35l1.45-1.32C18.6 15.36 22 12.28 22 8.5 22 5.42 19.58 3 16.5 3zm-4.4 15.55l-.1.1-.1-.1C7.14 14.24 4 11.39 4 8.5 4 6.5 5.5 5 7.5 5c1.54 0 3.04.99 3.57 2.36h1.87C13.46 5.99 14.96 5 16.5 5c2 0 3.5 1.5 3.5 3.5 0 2.89-3.14 5.74-7.9 10.05z';
const ICON_COMMENT = 'M21.99 4c0-1.1-.89-2-1.99-2H4c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h14l4 4-.01-18zM18 14H6v-2h12v2zm0-3H6V9h12v2zm0-3H6V6h12v2z';

// 文字数（絵文字なども1文字と数える）
const charCount = (text) => [...text].length;

// 日時を「2026/12/11 12:00」の形にする
function formatDate(value) {
  const d = new Date(value);
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}/${pad(d.getMonth() + 1)}/${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

// 今の日時を、ダミーデータと同じ形（YYYY-MM-DDTHH:mm:ss）で返す
function nowString() {
  const d = new Date();
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;
}

const byNewest = (a, b) => new Date(b.createdAt) - new Date(a.createdAt);
const byOldest = (a, b) => new Date(a.createdAt) - new Date(b.createdAt);

// ===== データの読み出し =====
const findUser = (id) => db.users.find((u) => u.id === id);
const findPost = (id) => db.posts.find((p) => p.id === id);
const me = () => findUser(state.currentUserId);
const likeCount = (postId) => db.likes.filter((l) => l.postId === postId).length;
const isLiked = (postId) => db.likes.some((l) => l.postId === postId && l.userId === state.currentUserId);
const commentLikeCount = (commentId) => db.commentLikes.filter((l) => l.commentId === commentId).length;
const isCommentLiked = (commentId) => db.commentLikes.some((l) => l.commentId === commentId && l.userId === state.currentUserId);
const commentCount = (postId) => db.comments.filter((c) => c.postId === postId).length; // 返信を含む
const followingIds = (userId) => db.follows.filter((f) => f.followerId === userId).map((f) => f.followingId);
const followerIds = (userId) => db.follows.filter((f) => f.followingId === userId).map((f) => f.followerId);
const isFollowing = (followerId, followingId) => db.follows.some((f) => f.followerId === followerId && f.followingId === followingId);

// ===== 入力チェック（エラーの文言は機能定義書の「5. エラーケース」のとおり） =====
function validateEmail(value) {
  if (value === '') return 'メールアドレスを入力してください';
  if (value.length > MAX_EMAIL) return `メールアドレスは${MAX_EMAIL}文字以内で入力してください`;
  if (!EMAIL_PATTERN.test(value)) return '正しいメールアドレスを入力してください';
  if (db.users.some((u) => u.email.toLowerCase() === value.toLowerCase())) return 'このメールアドレスは既に登録されています';
  return '';
}

function validatePassword(value) {
  if (value === '') return 'パスワードを入力してください';
  if (value.length < 8) return 'パスワードは8文字以上で入力してください';
  if (new TextEncoder().encode(value).length > MAX_PASSWORD_BYTES) return 'パスワードは72文字以内で入力してください';
  if (!/[A-Za-z]/.test(value) || !/[0-9]/.test(value)) return 'パスワードは英数字を含めて入力してください';
  return '';
}

function validateUsername(value, selfId = null) {
  if (value === '') return 'ユーザー名を入力してください';
  if (!USERNAME_PATTERN.test(value)) return 'ユーザー名は2〜30文字の英数字・アンダースコアで入力してください';
  // 大文字と小文字を区別せずに重複を確かめる（Taro と taro は同じ。データベース設計書 2.7）
  if (db.users.some((u) => u.username.toLowerCase() === value.toLowerCase() && u.id !== selfId)) return 'このユーザー名は既に使用されています';
  return '';
}

function validateText(value, kind) {
  // kind は「投稿テキスト」か「コメント」
  if (value.trim() === '') return `${kind}を入力してください`;
  if (charCount(value) > MAX_TEXT) return `${kind}は${MAX_TEXT}文字以内で入力してください`;
  return '';
}

function validateImageFile(file) {
  if (!IMAGE_TYPES.includes(file.type)) return 'JPG・PNG形式の画像を選択してください';
  if (file.size > MAX_IMAGE_BYTES) return '画像は5MB以下にしてください';
  return '';
}

// 画像ファイルを読み込んで、プレビュー用の URL（data URL）にする
function readImage(file, onLoad) {
  const reader = new FileReader();
  reader.onload = () => onLoad(reader.result);
  reader.readAsDataURL(file);
}

// フォームの欄の下にエラーを出す（空文字なら消す）
function setFieldError(inputId, message) {
  const box = document.querySelector(`[data-error-for="${inputId}"]`);
  if (box) box.textContent = message;
  const input = $(inputId);
  if (input && input.type !== 'file') input.classList.toggle('invalid', message !== '');
}

// 残り文字数の表示
function updateCounter(counterId, text, max) {
  const remaining = max - charCount(text);
  const counter = $(counterId);
  counter.textContent = `残り ${remaining}文字`;
  counter.classList.toggle('over', remaining < 0);
}

// ===== 画面遷移（セクションの表示・非表示で切り替える SPA 方式） =====
const AUTH_SCREENS = ['login', 'register'];
const SCREEN_IDS = {
  register: 'screen-register',
  login: 'screen-login',
  timeline: 'screen-timeline',
  detail: 'screen-detail',
  profile: 'screen-profile',
  profileEdit: 'screen-profile-edit',
  search: 'screen-search',
  follow: 'screen-follow',
};

function navigate(screen, params = {}, { push = true } = {}) {
  // 未ログインのときは、ログイン画面とユーザー登録画面だけを表示する
  if (!state.currentUserId && !AUTH_SCREENS.includes(screen)) {
    screen = 'login';
    params = {};
    push = false;
  }
  const same = state.screen === screen && JSON.stringify(state.params) === JSON.stringify(params);
  if (push && !same && state.screen && !AUTH_SCREENS.includes(state.screen)) {
    state.history.push({ screen: state.screen, params: state.params });
  }
  state.screen = screen;
  state.params = params;
  state.replyTo = null;
  document.querySelectorAll('.screen').forEach((section) => { section.hidden = true; });
  $(SCREEN_IDS[screen]).hidden = false;
  renderHeader();
  RENDERERS[screen](params, { fresh: true });
  window.scrollTo(0, 0);
}

// [← 戻る]：ひとつ前の画面へ（無ければタイムラインへ）
function goBack() {
  const prev = state.history.pop();
  if (prev) navigate(prev.screen, prev.params, { push: false });
  else navigate('timeline', {}, { push: false });
}

// 今の画面を描き直す（いいね・削除などのあと。スクロール位置はそのまま）
function refresh() {
  RENDERERS[state.screen](state.params, { fresh: false });
}

// ===== 共通ヘッダー =====
function renderHeader() {
  // ログイン画面・ユーザー登録画面では、ロゴだけを表示する
  $('header-nav').hidden = AUTH_SCREENS.includes(state.screen);
}

// ===== 共通の部品 =====

// アイコン（画像が無ければ、色付きの丸に頭文字）
function avatar(user, size = '') {
  const className = `avatar ${size}`.trim();
  if (user.iconUrl) return el('img', { className, src: user.iconUrl, alt: `${user.displayName} のアイコン` });
  return el('span', { className, style: `background:${user.color}`, 'aria-hidden': 'true', text: [...user.displayName][0] || '?' });
}

// アイコンを押すとプロフィール画面へ
function avatarLink(user, size = '') {
  return el('button', { type: 'button', className: 'avatar-link', 'aria-label': `${user.displayName} のプロフィール`, onClick: () => navigate('profile', { userId: user.id }) }, avatar(user, size));
}

// 表示名と @username（押すとプロフィール画面へ）
function userNames(user) {
  const open = () => navigate('profile', { userId: user.id });
  return el('div', { className: 'user-names' }, [
    el('button', { type: 'button', className: 'name-link', text: user.displayName, onClick: open }),
    el('button', { type: 'button', className: 'username-link', text: `@${user.username}`, onClick: open }),
  ]);
}

// 投稿カード
//   menu: 自分の投稿に [編集] [削除] を出す（タイムラインと、自分のプロフィール画面）
//   detail: 投稿詳細画面用（クリックで移動しない。日時は本文の下）
function postCard(post, { menu = false, detail = false } = {}) {
  const author = findUser(post.userId);
  const mine = post.userId === state.currentUserId;
  const liked = isLiked(post.id);

  const head = el('div', { className: 'post-head' }, [
    avatarLink(author),
    userNames(author),
    post.edited ? el('span', { className: 'edited', text: '編集済み' }) : null,
    detail ? null : el('span', { className: 'post-date', text: formatDate(post.createdAt) }),
  ]);
  if (detail && post.edited) head.querySelector('.edited').style.marginLeft = 'auto';

  const actions = el('div', { className: 'post-actions' }, [
    el('button', {
      type: 'button',
      className: `action-btn like-btn${liked ? ' liked' : ''}`,
      'aria-pressed': liked ? 'true' : 'false',
      title: liked ? 'いいねを取り消す' : 'いいね',
      onClick: () => toggleLike(post.id),
    }, [svgIcon(liked ? ICON_HEART : ICON_HEART_OUTLINE), el('span', { text: `いいね ${likeCount(post.id)}` })]),
    el('button', {
      type: 'button',
      className: 'action-btn comment-btn',
      title: 'コメント',
      onClick: () => { if (!detail) navigate('detail', { postId: post.id }); else $('comment-input').focus(); },
    }, [svgIcon(ICON_COMMENT), el('span', { text: `コメント ${commentCount(post.id)}` })]),
    menu && mine ? el('div', { className: 'post-menu' }, [
      el('button', { type: 'button', className: 'btn btn-outlined btn-small', text: '編集', onClick: () => openPostModal('edit', post.id) }),
      el('button', { type: 'button', className: 'btn btn-outlined btn-small danger-text', text: '削除', onClick: () => confirmDeletePost(post.id) }),
    ]) : null,
  ]);

  const card = el('article', { className: `card post-card${detail ? ' static' : ''}`, 'data-post-id': post.id }, [
    head,
    el('p', { className: 'post-text', text: post.content }),
    post.imageUrl ? el('img', { className: 'post-image', src: post.imageUrl, alt: '添付画像' }) : null,
    detail ? el('p', { className: 'post-date-line', text: formatDate(post.createdAt) }) : null,
    actions,
  ]);

  // 投稿カードを押すと、投稿詳細画面へ（ボタンを押したときは除く）
  if (!detail) {
    card.addEventListener('click', (event) => {
      if (event.target.closest('button, a, input, textarea')) return;
      navigate('detail', { postId: post.id });
    });
  }
  return card;
}

// ユーザーの行（検索結果・フォロー一覧。押すとプロフィール画面へ）
function userRow(user, { showBio = false } = {}) {
  return el('button', { type: 'button', className: 'user-row', onClick: () => navigate('profile', { userId: user.id }) }, [
    avatar(user),
    el('div', {}, [
      el('div', { className: 'user-row-names' }, [el('strong', { text: user.displayName }), el('span', { className: 'muted', text: `@${user.username}` })]),
      showBio && user.bio ? el('p', { className: 'user-row-bio', text: user.bio }) : null,
    ]),
  ]);
}

const emptyMessage = (text) => el('p', { className: 'empty', text });

// ===== 削除確認ダイアログ（SCR-11） =====
function openConfirm({ lines, okLabel = '削除する', onOk }) {
  $('confirm-message').replaceChildren(...lines.map((line) => el('p', { text: line })));
  $('confirm-ok').textContent = okLabel;
  state.confirmHandler = onOk;
  $('confirm-dialog').hidden = false;
  $('confirm-cancel').focus();
}

function closeConfirm() {
  $('confirm-dialog').hidden = true;
  state.confirmHandler = null;
}

// ===== いいね =====
function toggleLike(postId) {
  if (!findPost(postId)) { alert('投稿が見つかりません'); return; }
  const index = db.likes.findIndex((l) => l.postId === postId && l.userId === state.currentUserId);
  if (index >= 0) db.likes.splice(index, 1); // いいね済みなら取り消す
  else db.likes.push({ userId: state.currentUserId, postId }); // 1人1投稿1回まで
  refresh();
}

// コメント（返信を含む）へのいいね。投稿へのいいねと同じく、もう一度押すと取り消す
function toggleCommentLike(commentId) {
  if (!db.comments.some((c) => c.id === commentId)) { alert('コメントが見つかりません'); return; }
  const index = db.commentLikes.findIndex((l) => l.commentId === commentId && l.userId === state.currentUserId);
  if (index >= 0) db.commentLikes.splice(index, 1);
  else db.commentLikes.push({ userId: state.currentUserId, commentId }); // 1人1コメント1回まで
  refresh();
}

// ===== 投稿の削除 =====
function confirmDeletePost(postId) {
  const post = findPost(postId);
  if (!post) { alert('投稿が見つかりません'); return; }
  if (post.userId !== state.currentUserId) { alert('この投稿は編集・削除できません'); return; }
  openConfirm({
    lines: ['この投稿を削除しますか？', '削除した投稿は元に戻せません。'],
    okLabel: '削除する',
    onOk: () => {
      // 投稿を削除すると、その投稿のコメント・いいね・画像も削除される
      db.posts = db.posts.filter((p) => p.id !== postId);
      const commentIds = new Set(db.comments.filter((c) => c.postId === postId).map((c) => c.id));
      db.commentLikes = db.commentLikes.filter((l) => !commentIds.has(l.commentId));
      db.comments = db.comments.filter((c) => c.postId !== postId);
      db.likes = db.likes.filter((l) => l.postId !== postId);
      refresh();
    },
  });
}

// ===== 4・5. 投稿作成/編集モーダル =====
function openPostModal(mode, postId = null) {
  const post = postId ? findPost(postId) : null;
  if (mode === 'edit' && (!post || post.userId !== state.currentUserId)) { alert('この投稿は編集・削除できません'); return; }
  state.postModal = { mode, postId, image: post ? post.imageUrl : null };
  $('post-modal-title').textContent = mode === 'edit' ? '投稿を編集' : '投稿する';
  $('post-submit').textContent = mode === 'edit' ? '保存する' : '投稿する';
  $('post-text').value = post ? post.content : '';
  $('post-text').classList.remove('invalid');
  $('post-text-error').textContent = '';
  $('post-image-error').textContent = '';
  updateCounter('post-counter', $('post-text').value, MAX_TEXT);
  renderPostImagePreview();
  $('post-modal').hidden = false;
  $('post-text').focus();
}

function closePostModal() {
  $('post-modal').hidden = true;
}

function renderPostImagePreview() {
  const image = state.postModal.image;
  $('post-image-preview').hidden = !image;
  if (image) $('post-image-preview-img').src = image;
  $('post-image-button').textContent = image ? '画像を変更' : '画像添付';
}

function submitPost(event) {
  event.preventDefault();
  const content = $('post-text').value;
  const error = validateText(content, '投稿テキスト');
  $('post-text-error').textContent = error;
  $('post-text').classList.toggle('invalid', error !== '');
  if (error) return;

  const { mode, postId, image } = state.postModal;
  if (mode === 'edit') {
    const post = findPost(postId);
    if (!post) { $('post-text-error').textContent = '投稿が見つかりません'; return; }
    post.content = content;
    post.imageUrl = image;
    post.edited = true; // 編集した投稿には「編集済み」と表示する
  } else {
    db.posts.push({ id: newId(), userId: state.currentUserId, content, imageUrl: image, createdAt: nowString(), edited: false });
  }
  closePostModal();
  refresh();
}

// ===== 1. ユーザー登録画面 =====
const REGISTER_FIELDS = ['register-email', 'register-password', 'register-password-confirm', 'register-username'];

function registerFieldError(id) {
  const value = $(id).value;
  switch (id) {
    case 'register-email': return validateEmail(value.trim());
    case 'register-password': return validatePassword(value);
    case 'register-password-confirm':
      if (value === '') return 'パスワード確認を入力してください';
      return value === $('register-password').value ? '' : 'パスワードが一致しません';
    case 'register-username': return validateUsername(value.trim());
    default: return '';
  }
}

function renderRegister(params, { fresh }) {
  if (!fresh) return;
  $('register-form').reset();
  state.registerTouched.clear();
  REGISTER_FIELDS.forEach((id) => setFieldError(id, ''));
}

// リアルタイムバリデーション：入力した欄から、その場でエラーを表示する
function onRegisterInput(event) {
  const id = event.target.id;
  state.registerTouched.add(id);
  setFieldError(id, registerFieldError(id));
  // パスワードを変えたら、パスワード確認も確かめ直す
  if (id === 'register-password' && state.registerTouched.has('register-password-confirm')) {
    setFieldError('register-password-confirm', registerFieldError('register-password-confirm'));
  }
}

function submitRegister(event) {
  event.preventDefault();
  let ok = true;
  REGISTER_FIELDS.forEach((id) => {
    state.registerTouched.add(id);
    const message = registerFieldError(id);
    setFieldError(id, message);
    if (message) ok = false;
  });
  if (!ok) return;

  const username = $('register-username').value.trim();
  const email = $('register-email').value.trim();
  db.users.push({
    id: newId(),
    email,
    password: $('register-password').value,
    username,
    displayName: username, // 表示名は、登録時はユーザー名と同じ値にする
    bio: '',
    iconUrl: null,
    color: AVATAR_COLORS[db.users.length % AVATAR_COLORS.length],
    createdAt: nowString(),
  });
  // 登録完了後、ログイン画面に遷移する
  navigate('login', { notice: '登録が完了しました。ログインしてください。', email }, { push: false });
}

// ===== 2. ログイン画面 =====
function renderLogin(params, { fresh }) {
  if (!fresh) return;
  $('login-form').reset();
  $('login-error').hidden = true;
  $('login-notice').hidden = !params.notice;
  $('login-notice').textContent = params.notice || '';
  if (params.email) $('login-email').value = params.email;
}

function submitLogin(event) {
  event.preventDefault();
  const email = $('login-email').value.trim();
  const password = $('login-password').value;
  let message = '';
  if (email === '') message = 'メールアドレスを入力してください';
  else if (password === '') message = 'パスワードを入力してください';
  else {
    const user = db.users.find((u) => u.email.toLowerCase() === email.toLowerCase() && u.password === password);
    if (!user) message = 'メールアドレスまたはパスワードが正しくありません';
    else {
      // 本番では、アクセストークン（15分）を localStorage に、リフレッシュトークン（7日）を HttpOnly Cookie に保存する
      state.currentUserId = user.id;
      state.history = [];
      state.timelineTab = 'all'; // ログイン直後は全体タイムライン
      state.timelineLimit = PAGE_SIZE;
      navigate('timeline', {}, { push: false });
      return;
    }
  }
  $('login-notice').hidden = true;
  $('login-error').textContent = message;
  $('login-error').hidden = false;
}

function logout() {
  // 本番では、ブラウザに保存したトークンを消し、サーバーのリフレッシュトークンも無効にする
  state.currentUserId = null;
  state.history = [];
  closePostModal();
  closeConfirm();
  navigate('login', {}, { push: false });
}

// ===== 3. タイムライン画面 =====
function renderTimeline(params, { fresh }) {
  if (fresh) state.timelineLimit = PAGE_SIZE;
  document.querySelectorAll('[data-timeline-tab]').forEach((tab) => {
    const active = tab.dataset.timelineTab === state.timelineTab;
    tab.classList.toggle('active', active);
    tab.setAttribute('aria-selected', active ? 'true' : 'false');
  });

  let posts = [...db.posts].sort(byNewest);
  if (state.timelineTab === 'following') {
    // フォローしているユーザーの投稿と、自分の投稿
    const ids = new Set([...followingIds(state.currentUserId), state.currentUserId]);
    posts = posts.filter((p) => ids.has(p.userId));
  }

  const list = $('timeline-list');
  if (posts.length === 0) {
    list.replaceChildren(emptyMessage(state.timelineTab === 'following'
      ? 'フォロー中のユーザーの投稿がありません。ユーザーをフォローしてみましょう'
      : 'まだ投稿がありません'));
  } else {
    list.replaceChildren(...posts.slice(0, state.timelineLimit).map((p) => postCard(p, { menu: true })));
  }
  // 20件より多いときだけ、無限スクロールの目印を出す（見えたら続きを出す）
  $('timeline-more').hidden = posts.length <= state.timelineLimit;
}

// ===== 6. 投稿詳細画面 =====
function renderDetail(params, { fresh }) {
  const post = findPost(params.postId);
  if (fresh) {
    $('comment-input').value = '';
    $('comment-error').textContent = '';
    $('comment-input').classList.remove('invalid');
    updateCounter('comment-counter', '', MAX_TEXT);
  }
  const found = Boolean(post);
  $('detail-comment-title').hidden = !found;
  $('detail-comments').hidden = !found;
  $('comment-form').hidden = !found;
  if (!found) {
    $('detail-post').replaceChildren(emptyMessage('投稿が見つかりません'));
    return;
  }
  // 投稿詳細画面には、編集・削除メニューを表示しない
  $('detail-post').replaceChildren(postCard(post, { detail: true }));
  $('detail-comment-title').textContent = `コメント (${commentCount(post.id)}件)`;
  renderComments(post.id);
}

// コメントと返信を、古い順（時系列順）に、返信は返信先の下に並べる
function renderComments(postId) {
  const all = db.comments.filter((c) => c.postId === postId).sort(byOldest);
  const childrenOf = (parentId) => all.filter((c) => c.parentId === parentId);
  const items = [];
  const walk = (comment, depth) => {
    items.push(commentItem(comment, depth));
    childrenOf(comment.id).forEach((child) => walk(child, depth + 1));
  };
  childrenOf(null).forEach((comment) => walk(comment, 0));
  $('detail-comments').replaceChildren(...(items.length ? items : [emptyMessage('まだコメントがありません')]));

  // 返信の入力欄を開いたら、そこにカーソルを置く
  const replyInput = document.querySelector('.reply-form textarea');
  if (replyInput && document.activeElement !== replyInput) replyInput.focus();
}

function commentItem(comment, depth) {
  const author = findUser(comment.userId);
  const mine = comment.userId === state.currentUserId;
  const indent = Math.min(depth, 3); // 字下げは3段まで

  const text = el('p', { className: 'comment-text' });
  if (depth >= 4) {
    // 4段目より深い返信は、3段目と同じ位置に「@返信先のユーザー名」を付ける
    const parent = db.comments.find((c) => c.id === comment.parentId);
    const parentUser = parent ? findUser(parent.userId) : null;
    if (parentUser) text.append(el('span', { className: 'mention', text: `@${parentUser.username} ` }));
  }
  text.append(document.createTextNode(comment.content));

  const item = el('div', { className: `comment indent-${indent}`, 'data-comment-id': comment.id }, [
    el('div', { className: 'post-head' }, [
      avatarLink(author, 'avatar-small'),
      userNames(author),
      el('span', { className: 'post-date', text: formatDate(comment.createdAt) }),
    ]),
    text,
    el('div', { className: 'comment-actions' }, [
      el('div', { className: 'comment-actions-left' }, [
        el('button', {
          type: 'button',
          className: `action-btn comment-like-btn${isCommentLiked(comment.id) ? ' liked' : ''}`,
          'aria-pressed': isCommentLiked(comment.id) ? 'true' : 'false',
          title: isCommentLiked(comment.id) ? 'いいねを取り消す' : 'いいね',
          onClick: () => toggleCommentLike(comment.id),
        }, [svgIcon(isCommentLiked(comment.id) ? ICON_HEART : ICON_HEART_OUTLINE), el('span', { text: `いいね ${commentLikeCount(comment.id)}` })]),
        el('button', { type: 'button', className: 'link-btn reply-btn', text: '返信', onClick: () => { state.replyTo = comment.id; refresh(); } }),
      ]),
      mine ? el('button', { type: 'button', className: 'link-btn danger-text delete-comment-btn', text: '削除', onClick: () => confirmDeleteComment(comment.id) }) : null,
    ]),
  ]);
  if (state.replyTo === comment.id) item.append(replyForm(comment, author));
  return item;
}

function replyForm(parent, parentUser) {
  const input = el('textarea', { rows: '2', placeholder: '返信を入力...' });
  const error = el('p', { className: 'field-error' });
  const counter = el('span', { className: 'counter', text: `残り ${MAX_TEXT}文字` });
  input.addEventListener('input', () => {
    const remaining = MAX_TEXT - charCount(input.value);
    counter.textContent = `残り ${remaining}文字`;
    counter.classList.toggle('over', remaining < 0);
    error.textContent = '';
    input.classList.remove('invalid');
  });
  const submit = (event) => {
    event.preventDefault();
    const message = validateText(input.value, 'コメント');
    error.textContent = message;
    input.classList.toggle('invalid', message !== '');
    if (message) return;
    if (!db.comments.some((c) => c.id === parent.id)) { error.textContent = '返信先のコメントが見つかりません'; return; }
    db.comments.push({ id: newId(), postId: parent.postId, userId: state.currentUserId, parentId: parent.id, content: input.value, createdAt: nowString() });
    state.replyTo = null;
    refresh();
  };
  return el('form', { className: 'reply-form', novalidate: true, onSubmit: submit }, [
    el('p', { className: 'reply-to', text: `@${parentUser.username} さんに返信` }),
    input,
    el('div', { className: 'form-foot' }, [error, counter]),
    el('div', { className: 'reply-buttons' }, [
      el('button', { type: 'button', className: 'btn btn-outlined btn-small', text: 'キャンセル', onClick: () => { state.replyTo = null; refresh(); } }),
      el('button', { type: 'submit', className: 'btn btn-primary btn-small', text: '返信する' }),
    ]),
  ]);
}

function submitComment(event) {
  event.preventDefault();
  const post = findPost(state.params.postId);
  if (!post) { $('comment-error').textContent = '投稿が見つかりません'; return; }
  const content = $('comment-input').value;
  const message = validateText(content, 'コメント');
  $('comment-error').textContent = message;
  $('comment-input').classList.toggle('invalid', message !== '');
  if (message) return;
  db.comments.push({ id: newId(), postId: post.id, userId: state.currentUserId, parentId: null, content, createdAt: nowString() });
  $('comment-input').value = '';
  updateCounter('comment-counter', '', MAX_TEXT);
  refresh();
}

function confirmDeleteComment(commentId) {
  const comment = db.comments.find((c) => c.id === commentId);
  if (!comment) return;
  // 投稿の持ち主でも、他のユーザーのコメントは削除できない
  if (comment.userId !== state.currentUserId) { alert('このコメントは削除できません'); return; }
  const hasReplies = db.comments.some((c) => c.parentId === commentId);
  openConfirm({
    lines: hasReplies ? ['このコメントを削除しますか？', 'このコメントへの返信も削除されます。'] : ['このコメントを削除しますか？'],
    okLabel: '削除する',
    onOk: () => {
      // コメントを削除すると、そのコメントへの返信（返信への返信も）と、それらへのいいねも削除される
      const removeIds = new Set([commentId]);
      let added = true;
      while (added) {
        added = false;
        db.comments.forEach((c) => {
          if (c.parentId !== null && removeIds.has(c.parentId) && !removeIds.has(c.id)) { removeIds.add(c.id); added = true; }
        });
      }
      db.comments = db.comments.filter((c) => !removeIds.has(c.id));
      db.commentLikes = db.commentLikes.filter((l) => !removeIds.has(l.commentId)); // 削除したコメントへのいいねも消す
      refresh();
    },
  });
}

// ===== 7. プロフィール画面 =====
function renderProfile(params) {
  const user = findUser(params.userId);
  if (!user) {
    $('profile-avatar').replaceChildren();
    $('profile-action').replaceChildren();
    $('profile-display-name').textContent = 'ユーザーが見つかりません';
    ['profile-username', 'profile-bio', 'profile-following-count', 'profile-followers-count'].forEach((id) => { $(id).textContent = ''; });
    $('profile-posts').replaceChildren();
    $('profile-open-post-modal').hidden = true;
    return;
  }
  const mine = user.id === state.currentUserId;
  $('profile-avatar').replaceChildren(avatar(user, 'avatar-large'));

  // 自分にはプロフィール編集ボタン、他のユーザーにはフォロー/フォロー解除ボタン
  let action;
  if (mine) {
    action = el('button', { type: 'button', className: 'btn btn-outlined', text: 'プロフィール編集', onClick: () => navigate('profileEdit') });
  } else if (isFollowing(state.currentUserId, user.id)) {
    action = el('button', { type: 'button', className: 'btn btn-outlined follow-btn', text: 'フォロー中', title: 'フォローを解除する', onClick: () => confirmUnfollow(user.id) });
  } else {
    action = el('button', { type: 'button', className: 'btn btn-primary follow-btn', text: 'フォローする', onClick: () => follow(user.id) });
  }
  $('profile-action').replaceChildren(action);

  $('profile-display-name').textContent = user.displayName;
  $('profile-username').textContent = `@${user.username}`;
  $('profile-bio').textContent = user.bio;
  $('profile-following-count').replaceChildren(el('strong', { text: followingIds(user.id).length }), ' フォロー');
  $('profile-followers-count').replaceChildren(el('strong', { text: followerIds(user.id).length }), ' フォロワー');

  // 投稿と、自分の投稿の編集・削除は、自分のプロフィール画面でもできる
  $('profile-open-post-modal').hidden = !mine;
  const posts = db.posts.filter((p) => p.userId === user.id).sort(byNewest);
  $('profile-posts').replaceChildren(...(posts.length ? posts.map((p) => postCard(p, { menu: true })) : [emptyMessage('まだ投稿がありません')]));
}

function follow(userId) {
  if (userId === state.currentUserId) { alert('自分自身はフォローできません'); return; }
  if (!findUser(userId)) { alert('ユーザーが見つかりません'); return; }
  if (!isFollowing(state.currentUserId, userId)) db.follows.push({ followerId: state.currentUserId, followingId: userId });
  refresh();
}

function confirmUnfollow(userId) {
  const user = findUser(userId);
  if (!user) return;
  openConfirm({
    lines: [`@${user.username} さんのフォローを解除しますか？`],
    okLabel: '解除する',
    onOk: () => {
      db.follows = db.follows.filter((f) => !(f.followerId === state.currentUserId && f.followingId === userId));
      refresh();
    },
  });
}

// ===== 8. プロフィール編集画面 =====
const EDIT_FIELDS = ['edit-avatar-file', 'edit-display-name', 'edit-username', 'edit-bio'];

function renderProfileEdit(params, { fresh }) {
  const user = me();
  if (fresh) {
    state.editAvatar = user.iconUrl;
    $('edit-display-name').value = user.displayName;
    $('edit-username').value = user.username;
    $('edit-bio').value = user.bio;
    EDIT_FIELDS.forEach((id) => setFieldError(id, ''));
  }
  updateCounter('edit-bio-counter', $('edit-bio').value, MAX_BIO);
  renderEditAvatar();
}

function renderEditAvatar() {
  const user = me();
  $('edit-avatar-preview').replaceChildren(avatar({ ...user, iconUrl: state.editAvatar }, 'avatar-large'));
}

function submitProfileEdit(event) {
  event.preventDefault();
  const user = me();
  const displayName = $('edit-display-name').value.trim();
  const username = $('edit-username').value.trim();
  const bio = $('edit-bio').value;

  const errors = {
    'edit-display-name': displayName === '' ? '表示名を入力してください'
      : charCount(displayName) > MAX_DISPLAY_NAME ? `表示名は${MAX_DISPLAY_NAME}文字以内で入力してください` : '',
    'edit-username': validateUsername(username, user.id),
    'edit-bio': charCount(bio) > MAX_BIO ? `自己紹介文は${MAX_BIO}文字以内で入力してください` : '',
  };
  Object.entries(errors).forEach(([id, message]) => setFieldError(id, message));
  if (Object.values(errors).some((message) => message)) return;

  user.displayName = displayName;
  user.username = username;
  user.bio = bio;
  user.iconUrl = state.editAvatar;
  // 保存したら、プロフィール画面に戻る
  const prev = state.history[state.history.length - 1];
  if (prev && prev.screen === 'profile') state.history.pop();
  navigate('profile', { userId: user.id }, { push: false });
}

// ===== 9. ユーザー検索画面 =====
function renderSearch(params, { fresh }) {
  if (fresh) $('search-input').value = '';
  const query = $('search-input').value.trim().toLowerCase();
  let users;
  let empty;
  if (query === '') {
    // 検索欄が空のときは、自分とフォロー済みのユーザーを除いて、登録が新しい順に10人
    $('search-title').textContent = 'おすすめユーザー';
    const following = new Set(followingIds(state.currentUserId));
    users = db.users.filter((u) => u.id !== state.currentUserId && !following.has(u.id)).sort(byNewest).slice(0, RECOMMEND_LIMIT);
    empty = 'おすすめユーザーはいません';
  } else {
    // ユーザー名または表示名の部分一致（自分も含む）
    $('search-title').textContent = '検索結果';
    users = db.users.filter((u) => u.username.toLowerCase().includes(query) || u.displayName.toLowerCase().includes(query));
    empty = '該当するユーザーが見つかりません';
  }
  $('search-results').replaceChildren(...(users.length ? users.map((u) => userRow(u, { showBio: true })) : [emptyMessage(empty)]));
}

// ===== 10. フォロー/フォロワー一覧画面 =====
function renderFollow(params) {
  const user = findUser(params.userId);
  if (!user) {
    $('follow-owner').textContent = '';
    $('follow-list').replaceChildren(emptyMessage('ユーザーが見つかりません'));
    return;
  }
  document.querySelectorAll('[data-follow-tab]').forEach((tab) => {
    const active = tab.dataset.followTab === params.tab;
    tab.classList.toggle('active', active);
    tab.setAttribute('aria-selected', active ? 'true' : 'false');
  });
  $('follow-owner').textContent = `${user.displayName}（@${user.username}）`;
  const ids = params.tab === 'following' ? followingIds(user.id) : followerIds(user.id);
  const users = ids.map(findUser).filter(Boolean);
  const empty = params.tab === 'following' ? 'フォロー中のユーザーはいません' : 'フォロワーはいません';
  $('follow-list').replaceChildren(...(users.length ? users.map((u) => userRow(u)) : [emptyMessage(empty)]));
}

const RENDERERS = {
  register: renderRegister,
  login: renderLogin,
  timeline: renderTimeline,
  detail: renderDetail,
  profile: renderProfile,
  profileEdit: renderProfileEdit,
  search: renderSearch,
  follow: renderFollow,
};

// ===== イベントの登録 =====
function setup() {
  // ヘッダー
  $('header-logo').addEventListener('click', () => { if (state.currentUserId) navigate('timeline'); });
  $('header-search').addEventListener('click', () => navigate('search'));
  $('header-profile').addEventListener('click', () => navigate('profile', { userId: state.currentUserId }));
  $('header-logout').addEventListener('click', logout);
  document.querySelectorAll('[data-back]').forEach((button) => button.addEventListener('click', goBack));

  // ユーザー登録・ログイン
  $('register-form').addEventListener('submit', submitRegister);
  REGISTER_FIELDS.forEach((id) => $(id).addEventListener('input', onRegisterInput));
  $('go-login').addEventListener('click', () => navigate('login', {}, { push: false }));
  $('login-form').addEventListener('submit', submitLogin);
  $('go-register').addEventListener('click', () => navigate('register', {}, { push: false }));
  $('fill-demo').addEventListener('click', () => {
    $('login-email').value = 'demo@example.com';
    $('login-password').value = 'password123';
  });

  // タイムライン
  document.querySelectorAll('[data-timeline-tab]').forEach((tab) => tab.addEventListener('click', () => {
    state.timelineTab = tab.dataset.timelineTab;
    state.timelineLimit = PAGE_SIZE;
    refresh();
  }));
  // 無限スクロール：一覧の下の目印が画面に入ったら（下に着く200px手前から）、続きの20件を出す。
  // 出したあとも目印がまだ見えていれば、続けて出すよう、見張り直す。新しい投稿のお知らせ（30秒ごとの確認）は、ほかの人が投稿することが無いので作らない
  const moreObserver = new IntersectionObserver((entries) => {
    if (!entries.some((entry) => entry.isIntersecting) || $('timeline-more').hidden) return;
    state.timelineLimit += PAGE_SIZE;
    refresh();
    moreObserver.unobserve($('timeline-more'));
    moreObserver.observe($('timeline-more'));
  }, { rootMargin: '0px 0px 200px 0px' });
  moreObserver.observe($('timeline-more'));
  $('open-post-modal').addEventListener('click', () => openPostModal('create'));
  $('profile-open-post-modal').addEventListener('click', () => openPostModal('create'));

  // 投稿作成/編集モーダル
  $('post-form').addEventListener('submit', submitPost);
  $('post-text').addEventListener('input', () => {
    updateCounter('post-counter', $('post-text').value, MAX_TEXT);
    // 入力し直したら、前のエラーを消す（もう一度「投稿する」を押したときに確かめ直す）
    $('post-text-error').textContent = '';
    $('post-text').classList.remove('invalid');
  });
  $('post-modal-close').addEventListener('click', closePostModal);
  $('post-image-button').addEventListener('click', () => $('post-image-file').click());
  $('post-image-file').addEventListener('change', (event) => {
    const file = event.target.files[0];
    event.target.value = ''; // 同じファイルを選び直せるようにする
    if (!file) return;
    const message = validateImageFile(file);
    $('post-image-error').textContent = message;
    if (message) return;
    readImage(file, (url) => { state.postModal.image = url; renderPostImagePreview(); });
  });
  $('post-image-remove').addEventListener('click', () => { state.postModal.image = null; renderPostImagePreview(); });

  // 投稿詳細（コメント）
  $('comment-form').addEventListener('submit', submitComment);
  $('comment-input').addEventListener('input', () => {
    updateCounter('comment-counter', $('comment-input').value, MAX_TEXT);
    $('comment-error').textContent = '';
    $('comment-input').classList.remove('invalid');
  });

  // プロフィール
  $('profile-following-count').addEventListener('click', () => navigate('follow', { userId: state.params.userId, tab: 'following' }));
  $('profile-followers-count').addEventListener('click', () => navigate('follow', { userId: state.params.userId, tab: 'followers' }));

  // プロフィール編集
  $('profile-edit-form').addEventListener('submit', submitProfileEdit);
  $('edit-bio').addEventListener('input', () => updateCounter('edit-bio-counter', $('edit-bio').value, MAX_BIO));
  ['edit-display-name', 'edit-username', 'edit-bio'].forEach((id) => $(id).addEventListener('input', () => setFieldError(id, '')));
  $('edit-avatar-button').addEventListener('click', () => $('edit-avatar-file').click());
  $('edit-avatar-file').addEventListener('change', (event) => {
    const file = event.target.files[0];
    event.target.value = '';
    if (!file) return;
    const message = validateImageFile(file);
    setFieldError('edit-avatar-file', message);
    if (message) return;
    readImage(file, (url) => { state.editAvatar = url; renderEditAvatar(); });
  });

  // ユーザー検索（入力するたびに検索する）
  $('search-input').addEventListener('input', () => renderSearch(state.params, { fresh: false }));

  // フォロー/フォロワー一覧のタブ
  document.querySelectorAll('[data-follow-tab]').forEach((tab) => tab.addEventListener('click', () => {
    state.params = { ...state.params, tab: tab.dataset.followTab };
    refresh();
  }));

  // 削除確認ダイアログ
  $('confirm-ok').addEventListener('click', () => {
    const handler = state.confirmHandler;
    closeConfirm();
    if (handler) handler();
  });
  $('confirm-cancel').addEventListener('click', closeConfirm);
  $('confirm-close').addEventListener('click', closeConfirm);

  // モーダルの外側を押すか、Esc キーで閉じる
  $('post-modal').addEventListener('click', (event) => { if (event.target === $('post-modal')) closePostModal(); });
  $('confirm-dialog').addEventListener('click', (event) => { if (event.target === $('confirm-dialog')) closeConfirm(); });
  document.addEventListener('keydown', (event) => {
    if (event.key !== 'Escape') return;
    if (!$('confirm-dialog').hidden) closeConfirm();
    else if (!$('post-modal').hidden) closePostModal();
  });

  // 最初はログイン画面
  navigate('login', {}, { push: false });
}

setup();
