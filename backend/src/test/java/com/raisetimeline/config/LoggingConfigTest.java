package com.raisetimeline.config;

import static com.raisetimeline.TestLogging.field;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import com.raisetimeline.TestLogging;

import tools.jackson.databind.JsonNode;

/**
 * ログの設定（application.yml の logging）のテスト。ログ設計書（docs/logging.md）の 3〜5 章のとおりかを確かめる。
 * 環境変数 LOG_FORMAT・LOG_LEVEL・APP_ENV の代わりに、TestLogging で同じ名前の値を渡して、ログの設定を読み直す。
 * DB は使わない。
 */
@ExtendWith(OutputCaptureExtension.class)
class LoggingConfigTest {

	private static final Logger log = LoggerFactory.getLogger(LoggingConfigTest.class);

	private static final String TRACE_ID = "0af7651916cd43dd8448eb211c80319c";

	@AfterEach
	void tearDown() {
		MDC.clear();
		TestLogging.reset();
	}

	/** トレース ID・ユーザー ID（MDC）と、key-value の post.id を付けて、INFO を1行出す */
	private static void logWithContext(String message) {
		MDC.put("trace.id", TRACE_ID);
		MDC.put("user.id", "42");
		log.atInfo().addKeyValue("post.id", 10).log(message);
	}

	// --- 形（LOG_FORMAT） ---

	@Test
	void 書かなければ読みやすい文字のログでトレースIDとユーザーIDとkeyvalueも出る(CapturedOutput output) {
		TestLogging.configure();

		logWithContext("文字のログの確認");

		String line = TestLogging.line(output, "文字のログの確認");
		assertThat(line).doesNotStartWith("{")
				.contains(" INFO ")
				.contains("[trace.id=" + TRACE_ID + " user.id=42]")
				.contains("文字のログの確認 post.id=10");
	}

	@Test
	void LOG_FORMATがecsなら1行ずつJSONでECSの項目がそろう(CapturedOutput output) {
		TestLogging.configure("LOG_FORMAT=ecs", "APP_ENV=production");

		logWithContext("JSONのログの確認");

		// 出力のすべての行が、1行ずつ JSON として読める
		List<String> lines = TestLogging.lines(output);
		assertThat(lines).isNotEmpty().allSatisfy(line -> assertThat(TestLogging.parse(line).isObject()).isTrue());
		JsonNode json = TestLogging.json(output, "JSONのログの確認");
		assertThat(field(json, "@timestamp")).isNotBlank();
		assertThat(field(json, "log.level")).isEqualTo("INFO");
		assertThat(field(json, "log.logger")).isEqualTo(LoggingConfigTest.class.getName());
		assertThat(field(json, "service.name")).isEqualTo("raise-timeline-backend");
		assertThat(field(json, "service.environment")).isEqualTo("production");
		assertThat(field(json, "message")).isEqualTo("JSONのログの確認");
		assertThat(field(json, "trace.id")).isEqualTo(TRACE_ID);
		assertThat(field(json, "user.id")).isEqualTo("42");
		assertThat(field(json, "post.id")).isEqualTo("10");
	}

	@Test
	void MDCとkeyvalueで名前の頭が同じでも1つの入れ子にまとまり同じ項目が2つ出ない(CapturedOutput output) {
		TestLogging.configure("LOG_FORMAT=ecs");
		MDC.put("user.id", "42");

		// フォローのログは、MDC の user.id と、key-value の user.target.name を一緒に出す
		log.atInfo().addKeyValue("user.target.name", "hanako").log("頭が同じ名前の確認");

		// 同じ名前の項目が2つあると、TestLogging.json が読み取りのエラーにする
		JsonNode json = TestLogging.json(output, "頭が同じ名前の確認");
		assertThat(field(json, "user.id")).isEqualTo("42");
		assertThat(field(json, "user.target.name")).isEqualTo("hanako");
	}

	@Test
	void APP_ENVを書かなければ環境はlocal(CapturedOutput output) {
		TestLogging.configure("LOG_FORMAT=ecs");

		log.info("環境の確認");

		assertThat(field(TestLogging.json(output, "環境の確認"), "service.environment")).isEqualTo("local");
	}

	@Test
	void JSONでは例外がerrorの項目に入りスタックトレースも1行に収まる(CapturedOutput output) {
		TestLogging.configure("LOG_FORMAT=ecs");

		log.error("例外の確認", new IllegalStateException("テスト用の例外"));

		List<String> lines = TestLogging.lines(output);
		assertThat(lines).allSatisfy(line -> assertThat(TestLogging.parse(line).isObject()).isTrue());
		JsonNode json = TestLogging.json(output, "例外の確認");
		assertThat(field(json, "log.level")).isEqualTo("ERROR");
		assertThat(field(json, "error.type")).isEqualTo("java.lang.IllegalStateException");
		assertThat(field(json, "error.message")).isEqualTo("テスト用の例外");
		assertThat(field(json, "error.stack_trace")).contains("at com.raisetimeline.config.LoggingConfigTest");
	}

	// --- レベル（LOG_LEVEL） ---

	@Test
	void 書かなければこのアプリはDEBUGまで出る(CapturedOutput output) {
		TestLogging.configure();

		log.debug("DEBUGの確認");

		assertThat(log.isDebugEnabled()).isTrue();
		assertThat(TestLogging.line(output, "DEBUGの確認")).contains("DEBUG");
	}

	@Test
	void LOG_LEVELがINFOならDEBUGは出ない(CapturedOutput output) {
		TestLogging.configure("LOG_LEVEL=INFO");

		log.debug("出てはいけないDEBUG");
		log.info("INFOは出る");

		assertThat(log.isDebugEnabled()).isFalse();
		assertThat(output.getOut()).doesNotContain("出てはいけないDEBUG").contains("INFOは出る");
	}

	@Test
	void DEBUGでもすべてのMapperとライブラリはINFOのまま(CapturedOutput output) throws IOException {
		TestLogging.configure();

		// MyBatis は「Mapper の名前.メソッド名」のロガーで SQL と値を出す。repository パッケージのすべての Mapper を調べる
		Resource[] classes = new PathMatchingResourcePatternResolver()
				.getResources("classpath*:com/raisetimeline/*/repository/*.class");
		List<String> mappers = Arrays.stream(classes)
				.map(resource -> {
					try {
						String path = resource.getURL().getPath();
						return path.substring(path.indexOf("com/raisetimeline/"), path.length() - ".class".length())
								.replace('/', '.');
					} catch (IOException e) {
						throw new IllegalStateException(e);
					}
				})
				.toList();
		assertThat(mappers).hasSizeGreaterThanOrEqualTo(8);
		assertThat(mappers).allSatisfy(mapper -> {
			assertThat(LoggerFactory.getLogger(mapper).isDebugEnabled()).as(mapper).isFalse();
			assertThat(LoggerFactory.getLogger(mapper + ".findById").isDebugEnabled()).as(mapper).isFalse();
		});
		assertThat(LoggerFactory.getLogger("org.springframework").isDebugEnabled()).isFalse();
		assertThat(LoggerFactory.getLogger("org.mybatis").isDebugEnabled()).isFalse();
	}
}
