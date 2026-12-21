package com.raisetimeline.post.service;

import java.time.LocalDateTime;

import org.springframework.stereotype.Service;

import com.raisetimeline.auth.repository.UserMapper;
import com.raisetimeline.common.exception.BadRequestException;
import com.raisetimeline.common.exception.ForbiddenException;
import com.raisetimeline.common.exception.ResourceNotFoundException;
import com.raisetimeline.common.exception.SaveFailedException;
import com.raisetimeline.common.exception.UnauthorizedException;
import com.raisetimeline.common.storage.ImageStorage;
import com.raisetimeline.common.storage.ImageType;
import com.raisetimeline.entity.User;
import com.raisetimeline.post.dto.NewPostCountResponse;
import com.raisetimeline.post.dto.PostRequest;
import com.raisetimeline.post.dto.PostResponse;
import com.raisetimeline.post.repository.PostMapper;
import com.raisetimeline.post.repository.PostWithUser;

/**
 * 投稿の作成・取得・編集・削除（docs/features/post.md）と、新しい投稿の数（docs/features/timeline.md）。
 *
 * 画像のファイルは、DB のようにまとめて取り消す（ロールバックする）ことができない。そこで、次の順で行う。
 * - 新しい画像は、DB に書く前に保存する。DB に書けなかったら、保存した画像を消す
 * - 古い画像は、DB を変え終わってから消す（先に消すと、DB に書けなかったときに、画像だけが無くなるため）
 * DB を変える SQL はどの処理も1つだけなので、@Transactional は付けず、SQL が終わった時点で確定させる。
 */
@Service
public class PostService {

	static final String NOT_FOUND = "投稿が見つかりません";
	static final String NOT_OWNER = "この投稿は編集・削除できません";
	static final String SAVE_FAILED = "投稿に失敗しました。再度お試しください";
	static final String LOGIN_REQUIRED = "ログインしてください";
	static final String INVALID_TAB = "tab は all か following にしてください";

	/** since が無いときに使う、どの投稿よりも前の日時 */
	private static final LocalDateTime BEGINNING = LocalDateTime.of(2000, 1, 1, 0, 0);

	/** 画像を分けて置くフォルダの名前 */
	private static final String IMAGE_FOLDER = "posts";

	private final PostMapper postMapper;
	private final UserMapper userMapper;
	private final ImageStorage imageStorage;

	public PostService(PostMapper postMapper, UserMapper userMapper, ImageStorage imageStorage) {
		this.postMapper = postMapper;
		this.userMapper = userMapper;
		this.imageStorage = imageStorage;
	}

	/** 投稿する */
	public PostResponse create(Long userId, PostRequest request) {
		// JWT は正しいが、ユーザーがもういないとき（開発用 DB を作り直したあと、など）
		User user = userMapper.findById(userId);
		if (user == null) {
			throw new UnauthorizedException(LOGIN_REQUIRED);
		}
		String imageUrl = saveImage(request);
		// 応答に使う、投稿した人の情報も入れておき、追加したあとに読み直さない。いいねとコメントは、まだ0件
		PostWithUser post = new PostWithUser();
		post.setUserId(userId);
		post.setUsername(user.getUsername());
		post.setDisplayName(user.getDisplayName());
		post.setIconImageUrl(user.getIconImageUrl());
		post.setContent(request.content());
		post.setImageUrl(imageUrl);
		try {
			postMapper.insert(post);
		} catch (RuntimeException e) {
			imageStorage.delete(imageUrl);
			throw new SaveFailedException(SAVE_FAILED, e);
		}
		return PostResponse.from(post);
	}

	/** 投稿を1件返す。userId は見ている人（いいね済みかを調べるのに使う） */
	public PostResponse get(Long userId, Long id) {
		return PostResponse.from(find(userId, id));
	}

	/**
	 * since より後に投稿された数を返す（タイムライン機能定義書 2.3 の、新しい投稿のお知らせ）。
	 *
	 * @param userId 見ている人（フォロー中タイムラインの範囲を決めるのに使う）
	 * @param since 画面に出ている一番新しい投稿の日時。null なら（画面に投稿が1つも無いとき）、すべての投稿を数える
	 * @param tab all（全体タイムライン）か following（フォロー中タイムライン）
	 */
	public NewPostCountResponse countNew(Long userId, LocalDateTime since, String tab) {
		LocalDateTime from = since == null ? BEGINNING : since;
		long count = switch (tab) {
			case "all" -> postMapper.countNewer(from);
			case "following" -> postMapper.countNewerFollowing(userId, from);
			default -> throw new BadRequestException(INVALID_TAB);
		};
		return new NewPostCountResponse(count);
	}

	/** 自分の投稿を編集する。画像は、新しい画像があれば差し替え、「外す」なら無しにし、どちらでもなければそのまま残す */
	public PostResponse update(Long userId, Long id, PostRequest request) {
		PostWithUser post = findOwn(userId, id);
		String oldImageUrl = post.getImageUrl();
		String newImageUrl = saveImage(request);
		String imageUrl = newImageUrl == null && !request.wantsImageRemoved() ? oldImageUrl : newImageUrl;
		// いいね数などは、上で読んだものを応答に使い、変えたあとに読み直さない
		post.setContent(request.content());
		post.setImageUrl(imageUrl);

		int updated;
		try {
			updated = postMapper.update(post);
		} catch (RuntimeException e) {
			imageStorage.delete(newImageUrl);
			throw new SaveFailedException(SAVE_FAILED, e);
		}
		if (updated == 0) {
			// 上で確かめたあと、別の画面でこの投稿が削除されたとき
			imageStorage.delete(newImageUrl);
			throw new ResourceNotFoundException(NOT_FOUND);
		}
		if (oldImageUrl != null && !oldImageUrl.equals(imageUrl)) {
			imageStorage.delete(oldImageUrl);
		}
		return PostResponse.from(post);
	}

	/** 自分の投稿を削除する。画像も消す */
	public void delete(Long userId, Long id) {
		PostWithUser post = findOwn(userId, id);
		postMapper.delete(id);
		imageStorage.delete(post.getImageUrl());
	}

	private PostWithUser find(Long userId, Long id) {
		PostWithUser post = postMapper.findById(id, userId);
		if (post == null) {
			throw new ResourceNotFoundException(NOT_FOUND);
		}
		return post;
	}

	/** 自分の投稿を探す。ほかの人の投稿なら 403 にする */
	private PostWithUser findOwn(Long userId, Long id) {
		PostWithUser post = find(userId, id);
		if (!post.getUserId().equals(userId)) {
			throw new ForbiddenException(NOT_OWNER);
		}
		return post;
	}

	/** 画像が送られてきていれば保存し、その URL を返す。無ければ null */
	private String saveImage(PostRequest request) {
		if (!ImageType.isSent(request.image())) {
			return null;
		}
		ImageType type = ImageType.detect(request.image());
		try {
			return imageStorage.save(request.image(), type, IMAGE_FOLDER);
		} catch (RuntimeException e) {
			throw new SaveFailedException(SAVE_FAILED, e);
		}
	}
}
