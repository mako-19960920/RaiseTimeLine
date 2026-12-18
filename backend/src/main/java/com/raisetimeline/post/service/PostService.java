package com.raisetimeline.post.service;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import com.raisetimeline.auth.repository.UserMapper;
import com.raisetimeline.common.exception.ForbiddenException;
import com.raisetimeline.common.exception.ResourceNotFoundException;
import com.raisetimeline.common.exception.SaveFailedException;
import com.raisetimeline.common.exception.UnauthorizedException;
import com.raisetimeline.common.storage.ImageStorage;
import com.raisetimeline.common.storage.ImageType;
import com.raisetimeline.entity.Post;
import com.raisetimeline.post.dto.PostRequest;
import com.raisetimeline.post.dto.PostResponse;
import com.raisetimeline.post.event.PostCreatedEvent;
import com.raisetimeline.post.repository.PostMapper;
import com.raisetimeline.post.repository.PostWithUser;

/**
 * 投稿の作成・取得・編集・削除（docs/features/post.md）。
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

	/** 画像を分けて置くフォルダの名前 */
	private static final String IMAGE_FOLDER = "posts";

	private final PostMapper postMapper;
	private final UserMapper userMapper;
	private final ImageStorage imageStorage;
	private final ApplicationEventPublisher eventPublisher;

	public PostService(PostMapper postMapper, UserMapper userMapper, ImageStorage imageStorage,
			ApplicationEventPublisher eventPublisher) {
		this.postMapper = postMapper;
		this.userMapper = userMapper;
		this.imageStorage = imageStorage;
		this.eventPublisher = eventPublisher;
	}

	/** 投稿する */
	public PostResponse create(Long userId, PostRequest request) {
		// JWT は正しいが、ユーザーがもういないとき（開発用 DB を作り直したあと、など）
		if (userMapper.findById(userId) == null) {
			throw new UnauthorizedException(LOGIN_REQUIRED);
		}
		String imageUrl = saveImage(request);
		Post post = new Post();
		post.setUserId(userId);
		post.setContent(request.content());
		post.setImageUrl(imageUrl);
		try {
			postMapper.insert(post);
		} catch (RuntimeException e) {
			imageStorage.delete(imageUrl);
			throw new SaveFailedException(SAVE_FAILED, e);
		}
		// タイムラインを開いている画面へ、新しい投稿を知らせる（TimelineWebSocketHandler）
		eventPublisher.publishEvent(new PostCreatedEvent(post.getId(), userId));
		return get(userId, post.getId());
	}

	/** 投稿を1件返す。userId は見ている人（いいね済みかを調べるのに使う） */
	public PostResponse get(Long userId, Long id) {
		return PostResponse.from(find(userId, id));
	}

	/** 自分の投稿を編集する。画像は、新しい画像があれば差し替え、「外す」なら無しにし、どちらでもなければそのまま残す */
	public PostResponse update(Long userId, Long id, PostRequest request) {
		PostWithUser post = findOwn(userId, id);
		String oldImageUrl = post.getImageUrl();
		String newImageUrl = saveImage(request);
		String imageUrl = newImageUrl == null && !request.wantsImageRemoved() ? oldImageUrl : newImageUrl;

		int updated;
		try {
			updated = postMapper.update(id, request.content(), imageUrl);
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
		return get(userId, id);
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
