package com.raisetimeline.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * API 仕様書（Swagger UI。http://localhost:8081/swagger-ui.html）の設定。
 * API の一覧・入力・応答は、springdoc-openapi がコントローラーと DTO から自動で作る。ここに書くのは、全体の説明とログインの方法だけ。
 */
@Configuration
public class OpenApiConfig {

	private static final String BEARER = "bearerAuth";

	private static final String DESCRIPTION = """
			鍵のマークが付いた API は、ログインが必要です。「ログイン」の応答の accessToken を、右の「Authorize」に入れると呼べます。

			「Execute」を押すと、本当にデータが変わります。

			エラーのときは、どの API も `{ "status": 400, "message": "投稿テキストを入力してください" }` の形で返します。""";

	@Bean
	OpenAPI openApi() {
		return new OpenAPI()
				.info(new Info().title("RaiseTimeLine API").version("1.0").description(DESCRIPTION))
				.components(new Components().addSecuritySchemes(BEARER,
						new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
				// どの API もログインが必要、を基本にする。要らない API は @SecurityRequirements で外す（AuthController）
				.addSecurityItem(new SecurityRequirement().addList(BEARER));
	}
}
