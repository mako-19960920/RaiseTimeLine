package com.raisetimeline;

import java.util.Arrays;
import java.util.List;

import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;

import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * ログの設定（application.yml の logging）を、環境変数を変えたつもりで読み直す、テスト用の手伝い。
 * ログの設定はアプリ全体で1つなので、DB も Web も使わない小さな Spring Boot アプリを起動して、ログの設定だけを読み直す。
 * 本物の application.yml を読むので、設定の書き間違いにも気づける。
 * 設定を変えたテストは、終わったら必ず reset() で、環境変数を書かないとき（開発用）の設定に戻す。
 */
public final class TestLogging {

	/** 同じ名前の項目が2つある JSON は、読み取りのエラーにする（JSON として正しくないログに気づけるように） */
	private static final JsonMapper JSON = JsonMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build();

	private TestLogging() {
	}

	/** 環境変数の代わりに properties（例：LOG_FORMAT=ecs）を渡して、ログの設定を読み直す */
	public static void configure(String... properties) {
		// 「設定済み」の印を消す。消さないと、Spring Boot は設定済みとみなして読み直さない
		LoggingSystem.get(TestLogging.class.getClassLoader()).cleanUp();
		try (ConfigurableApplicationContext ignored = new SpringApplicationBuilder(Empty.class)
				.web(WebApplicationType.NONE)
				.bannerMode(Banner.Mode.OFF)
				.logStartupInfo(false)
				.properties(properties)
				.run()) {
			// 起動したときにログの設定が読み直されるので、すぐ閉じてよい（閉じても設定は残る）
		}
	}

	/** 環境変数を書かないとき（開発用）の設定に戻す */
	public static void reset() {
		configure();
	}

	/** 受け取った出力を1行ずつに分ける（空の行は除く） */
	public static List<String> lines(CapturedOutput output) {
		return Arrays.stream(output.getOut().split("\\R")).filter(line -> !line.isBlank()).toList();
	}

	/** text を含む行。無ければテストを失敗させる */
	public static String line(CapturedOutput output, String text) {
		return lines(output).stream()
				.filter(line -> line.contains(text))
				.findFirst()
				.orElseThrow(() -> new AssertionError("「" + text + "」を含むログがありません。出力：\n" + output.getOut()));
	}

	/** text を含む最後の行を、JSON として読む（形を切り替える前の、文字の行が先にあってもよいように） */
	public static JsonNode json(CapturedOutput output, String text) {
		List<String> matched = lines(output).stream().filter(line -> line.contains(text)).toList();
		if (matched.isEmpty()) {
			throw new AssertionError("「" + text + "」を含むログがありません。出力：\n" + output.getOut());
		}
		return JSON.readTree(matched.getLast());
	}

	/** 1行を JSON として読む（読めなければ例外） */
	public static JsonNode parse(String line) {
		return JSON.readTree(line);
	}

	/**
	 * ECS の名前（例：log.level）で値を取り出す。無ければ null。
	 * 入れ子（{"log":{"level":...}}）でも、点の付いた名前のまま（{"log.level":...}）でも読めるようにする。
	 */
	public static String field(JsonNode node, String name) {
		JsonNode found = find(node, name);
		return found == null || found.isNull() ? null : found.asString();
	}

	private static JsonNode find(JsonNode node, String name) {
		if (node == null) {
			return null;
		}
		if (node.has(name)) {
			return node.get(name);
		}
		for (int dot = name.indexOf('.'); dot > 0; dot = name.indexOf('.', dot + 1)) {
			JsonNode found = find(node.get(name.substring(0, dot)), name.substring(dot + 1));
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/** 何も Bean を持たない、空の設定。ログの設定を読み直すためだけに起動する */
	@Configuration(proxyBeanMethods = false)
	static class Empty {
	}
}
