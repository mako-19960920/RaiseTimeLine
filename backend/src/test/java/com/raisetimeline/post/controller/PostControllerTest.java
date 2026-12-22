package com.raisetimeline.post.controller;

import static com.raisetimeline.LogCapture.mdc;
import static com.raisetimeline.LogCapture.value;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.SecurityFilterAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

import com.raisetimeline.LogCapture;
import com.raisetimeline.auth.security.JwtTokenProvider;
import com.raisetimeline.common.dto.UserSummary;
import com.raisetimeline.common.exception.ForbiddenException;
import com.raisetimeline.common.exception.ResourceNotFoundException;
import com.raisetimeline.common.exception.SaveFailedException;
import com.raisetimeline.config.SecurityConfig;
import com.raisetimeline.entity.User;
import com.raisetimeline.post.dto.PostRequest;
import com.raisetimeline.post.dto.PostResponse;
import com.raisetimeline.post.service.PostService;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;

/**
 * 投稿のコントローラーだけのテスト。
 * @WebMvcTest は、画面とのやり取りの部分（コントローラー・入力チェック・エラーの応答・ログインの確認）だけを動かす。
 * PostService は偽物（モック）に取り替えるので、DB は要らない。DB までつないだ動きは PostApiTest で確かめる。
 * ログインの確認は本物で確かめたいので、SecurityConfig と JwtTokenProvider と、Spring Security の自動設定を読み込む
 * （@WebMvcTest だけでは、このどれも読み込まれない）。
 */
@WebMvcTest(PostController.class)
@ImportAutoConfiguration({ ServletWebSecurityAutoConfiguration.class, SecurityFilterAutoConfiguration.class })
@Import({ SecurityConfig.class, JwtTokenProvider.class })
@ActiveProfiles("test")
class PostControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JwtTokenProvider jwtTokenProvider;

	@MockitoBean
	private PostService postService;

	/** このアプリのログを、出来事のまま受け取る（成功のログのテストで使う） */
	private LogCapture logs;

	@BeforeEach
	void startLogCapture() {
		logs = LogCapture.app();
	}

	@AfterEach
	void stopLogCapture() {
		logs.close();
	}

	@Test
	void 投稿するとログイン中の人と入力をサービスに渡し201を返す() throws Exception {
		given(postService.create(eq(1L), any())).willReturn(response());

		perform(multipart("/api/posts").file(new MockMultipartFile("image", "a.png", null, new byte[] { 1 }))
				.param("content", "こんにちは"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(10))
				.andExpect(jsonPath("$.content").value("こんにちは"))
				.andExpect(jsonPath("$.user.username").value("taro"));

		ArgumentCaptor<PostRequest> request = ArgumentCaptor.forClass(PostRequest.class);
		verify(postService).create(eq(1L), request.capture());
		assertThat(request.getValue().content()).isEqualTo("こんにちは");
		assertThat(request.getValue().image().getOriginalFilename()).isEqualTo("a.png");
	}

	@Test
	void 文章が空なら400を返しサービスを呼ばない() throws Exception {
		perform(multipart("/api/posts").param("content", " "))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("投稿テキストを入力してください"));
		verifyNoInteractions(postService);
	}

	@Test
	void 文章が281文字なら400を返しサービスを呼ばない() throws Exception {
		perform(multipart("/api/posts").param("content", "あ".repeat(281)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("投稿テキストは280文字以内で入力してください"));
		verifyNoInteractions(postService);
	}

	@Test
	void サービスが見つからないと伝えたら404を返す() throws Exception {
		given(postService.get(1L, 99L)).willThrow(new ResourceNotFoundException("投稿が見つかりません"));

		perform(get("/api/posts/99"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.message").value("投稿が見つかりません"));
	}

	@Test
	void サービスがほかの人の投稿だと伝えたら403を返す() throws Exception {
		willThrow(new ForbiddenException("この投稿は編集・削除できません")).given(postService).delete(1L, 10L);

		perform(delete("/api/posts/10"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.status").value(403))
				.andExpect(jsonPath("$.message").value("この投稿は編集・削除できません"));
	}

	@Test
	void 削除できたら中身の無い204を返す() throws Exception {
		perform(delete("/api/posts/10")).andExpect(status().isNoContent());

		verify(postService).delete(1L, 10L);
	}

	@Test
	void ログインしていないと401を返しサービスを呼ばない() throws Exception {
		mockMvc.perform(get("/api/posts/10"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.message").value("ログインしてください"));
		verifyNoInteractions(postService);
	}

	// ---------- 成功のログ（ログ設計書「9. 成功のログとロールバック」「10.2」） ----------

	/** 本文と画像の URL。ログに出てはいけない */
	private static final String SECRET_CONTENT = "ログに出してはいけない本文";
	private static final String SECRET_IMAGE_URL = "/images/log-secret-image.png";

	@Test
	void 投稿できたらINFOで投稿のIDと処理の種類を出し本文と画像のURLは出さない() throws Exception {
		given(postService.create(eq(1L), any())).willReturn(response(SECRET_CONTENT, SECRET_IMAGE_URL));

		MvcResult result = perform(multipart("/api/posts").param("content", SECRET_CONTENT))
				.andExpect(status().isCreated()).andReturn();

		ILoggingEvent event = logs.event("投稿しました");
		assertThat(event.getLevel()).isEqualTo(Level.INFO);
		assertThat(value(event, "event.action")).isEqualTo("post-create");
		assertThat(value(event, "post.id")).isEqualTo(10L);
		// トレース ID とユーザー ID は MDC で付く。トレース ID は応答のヘッダーと同じ
		assertThat(mdc(event, "trace.id")).isEqualTo(result.getResponse().getHeader("X-Request-Id"));
		assertThat(mdc(event, "user.id")).isEqualTo("1");
		assertThat(logs.everything()).doesNotContain(SECRET_CONTENT).doesNotContain(SECRET_IMAGE_URL)
				.doesNotContain("log-secret-image");
	}

	@Test
	void 編集できたらINFOで投稿のIDを出し本文は出さない() throws Exception {
		given(postService.update(eq(1L), eq(10L), any())).willReturn(response(SECRET_CONTENT, SECRET_IMAGE_URL));

		perform(multipart(HttpMethod.PUT, "/api/posts/10").param("content", SECRET_CONTENT)).andExpect(status().isOk());

		ILoggingEvent event = logs.event("投稿を編集しました");
		assertThat(value(event, "event.action")).isEqualTo("post-update");
		assertThat(value(event, "post.id")).isEqualTo(10L);
		assertThat(logs.everything()).doesNotContain(SECRET_CONTENT).doesNotContain(SECRET_IMAGE_URL);
	}

	@Test
	void 削除できたらINFOで投稿のIDを出す() throws Exception {
		perform(delete("/api/posts/10")).andExpect(status().isNoContent());

		ILoggingEvent event = logs.event("投稿を削除しました");
		assertThat(value(event, "event.action")).isEqualTo("post-delete");
		assertThat(value(event, "post.id")).isEqualTo(10L);
	}

	@Test
	void 保存に失敗したら500で成功のログは出さずERRORだけを同じトレースIDで出す() throws Exception {
		// サービスの中で保存に失敗した（DB の変更は確定していない）
		given(postService.create(eq(1L), any()))
				.willThrow(new SaveFailedException("投稿を保存できませんでした", new IllegalStateException("DB の失敗")));

		MvcResult result = perform(multipart("/api/posts").param("content", SECRET_CONTENT))
				.andExpect(status().isInternalServerError()).andReturn();

		assertThat(logs.messages()).doesNotContain("投稿しました");
		ILoggingEvent error = logs.event("保存に失敗しました");
		assertThat(error.getLevel()).isEqualTo(Level.ERROR);
		assertThat(mdc(error, "trace.id")).isEqualTo(result.getResponse().getHeader("X-Request-Id"));
		assertThat(logs.everything()).doesNotContain(SECRET_CONTENT);
	}

	@Test
	void ほかの人の投稿の編集は403で成功のログは出さない() throws Exception {
		given(postService.update(eq(1L), eq(10L), any())).willThrow(new ForbiddenException("この投稿は編集・削除できません"));

		perform(multipart(HttpMethod.PUT, "/api/posts/10").param("content", SECRET_CONTENT))
				.andExpect(status().isForbidden());

		assertThat(logs.messages()).doesNotContain("投稿を編集しました");
	}

	@Test
	void 無い投稿の削除は404で成功のログは出さない() throws Exception {
		willThrow(new ResourceNotFoundException("投稿が見つかりません")).given(postService).delete(1L, 99L);

		perform(delete("/api/posts/99")).andExpect(status().isNotFound());

		assertThat(logs.messages()).doesNotContain("投稿を削除しました");
	}

	@Test
	void 入力が正しくないときはサービスを呼ばず成功のログも出さない() throws Exception {
		perform(multipart("/api/posts").param("content", " ")).andExpect(status().isBadRequest());

		verifyNoInteractions(postService);
		assertThat(logs.messages()).doesNotContain("投稿しました");
	}

	// ---------- 手伝い ----------

	/** ユーザー 1 としてログインして呼ぶ */
	private ResultActions perform(AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
		User user = new User();
		user.setId(1L);
		user.setEmail("taro@example.com");
		return mockMvc.perform(
				request.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtTokenProvider.createToken(user)));
	}

	private static PostResponse response() {
		return response("こんにちは", null);
	}

	private static PostResponse response(String content, String imageUrl) {
		return new PostResponse(10L, content, imageUrl, LocalDateTime.of(2026, 12, 21, 10, 0), false, 0, false, 0,
				new UserSummary(1L, "taro", "太郎", null));
	}
}
