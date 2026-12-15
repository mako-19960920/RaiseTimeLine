package com.raisetimeline;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * テストで使う PostgreSQL 17。テストのときだけ、Docker で使い捨てのものを立てる（Testcontainers）。
 * 開発用の DB（5434）には触らない。接続先は @ServiceConnection が自動で設定する。
 * テストのクラスどうしで同じ設定を使うので、PostgreSQL は1つだけ立ち上がる。
 * Docker が止まっているとテストは失敗する（黙って飛ばさない）。
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgresContainer() {
		return new PostgreSQLContainer("postgres:17");
	}
}
