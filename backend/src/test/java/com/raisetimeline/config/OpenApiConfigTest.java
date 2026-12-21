package com.raisetimeline.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.raisetimeline.TestcontainersConfiguration;

/**
 * API 仕様書（Swagger UI）のテスト。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class OpenApiConfigTest {

	/** 仕様書に載っている API 1つ。locked は、鍵のマークが付くか */
	private record Api(String method, String path, String summary, boolean locked) {
	}

	@Autowired
	private MockMvc mockMvc;

	@Test
	void ログインしなくても仕様書のページを開ける() throws Exception {
		mockMvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
		mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
	}

	@Test
	void すべてのAPIが説明付きで載る() throws Exception {
		assertThat(apis()).hasSize(28)
				.allSatisfy(api -> assertThat(api.path()).startsWith("/api/"))
				.allSatisfy(api -> assertThat(api.summary()).as(api.method() + " " + api.path()).isNotBlank());
	}

	@Test
	void 入力チェック用の項目は載らない() throws Exception {
		assertThat(docs()).contains("\"PostRequest\"")
				.doesNotContain("contentPresent", "WithinLimit", "passwordMatching");
	}

	/**
	 * 鍵のマークがある API は、ログインしていないと認証で止まり、API まで届かない（handler が null）。無い API は届く。
	 * ステータスだけでは見分けられない（トークンの更新は、Cookie が無いと、API 自身が 401 を返す）。
	 */
	@Test
	void 鍵のマークが実際の認証と一致する() throws Exception {
		List<Api> apis = apis();

		assertThat(apis).filteredOn(api -> !api.locked()).extracting(Api::path).containsExactlyInAnyOrder(
				"/api/auth/register", "/api/auth/login", "/api/auth/refresh", "/api/auth/logout");
		for (Api api : apis) {
			String url = api.path().replace("{username}", "taro").replaceAll("\\{\\w+}", "1");
			MvcResult result = mockMvc.perform(request(HttpMethod.valueOf(api.method().toUpperCase()), url)
					.contentType(MediaType.APPLICATION_JSON).content("{}")).andReturn();

			assertThat(result.getHandler() == null).as(api.method() + " " + api.path()).isEqualTo(api.locked());
			if (api.locked()) {
				assertThat(result.getResponse().getStatus()).as(api.path()).isEqualTo(401);
			}
		}
	}

	private String docs() throws Exception {
		return mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
	}

	/** API ごとに security が書いてあれば（空なら鍵なし）それを、無ければ全体の決まり（鍵あり）を使う */
	private List<Api> apis() throws Exception {
		Map<String, Object> docs = JsonPath.read(docs(), "$");
		Object common = docs.get("security");
		Map<String, Map<String, Map<String, Object>>> paths = JsonPath.read(docs, "$.paths");
		List<Api> apis = new ArrayList<>();
		paths.forEach((path, methods) -> methods.forEach((method, api) -> {
			List<?> security = (List<?>) api.getOrDefault("security", common);
			apis.add(new Api(method, path, (String) api.get("summary"), !security.isEmpty()));
		}));
		return apis;
	}
}
