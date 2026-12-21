import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.api.tasks.testing.logging.TestLogEvent

plugins {
	java
	id("org.springframework.boot") version "4.0.3"
	id("io.spring.dependency-management") version "1.1.7"
}

group = "com.raisetimeline"
version = "0.0.1-SNAPSHOT"

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(25)
	}
}

repositories {
	mavenCentral()
}

// Spring Boot が版を決めないライブラリの版
val mybatisVersion = "4.0.1" // Spring Boot 4.0 用の MyBatis
val jjwtVersion = "0.12.7"
val awsSdkVersion = "2.61.4"
val springdocVersion = "3.0.2" // Spring Boot 4.0 用。3.1 以降は、新しい Spring Boot 用

dependencies {
	implementation("org.springframework.boot:spring-boot-starter-webmvc")
	implementation("org.springframework.boot:spring-boot-starter-security")
	implementation("org.springframework.boot:spring-boot-starter-validation")
	// テーブルの作成と変更を、番号付きの SQL（src/main/resources/db/migration）で管理する
	implementation("org.springframework.boot:spring-boot-starter-flyway")
	// DB アクセス。SQL は Mapper のアノテーション（@Select・@Insert など）に書く
	implementation("org.mybatis.spring.boot:mybatis-spring-boot-starter:$mybatisVersion")
	// JWT を作る・確かめる
	implementation("io.jsonwebtoken:jjwt-api:$jjwtVersion")
	runtimeOnly("io.jsonwebtoken:jjwt-impl:$jjwtVersion")
	runtimeOnly("io.jsonwebtoken:jjwt-jackson:$jjwtVersion")
	// API のコードから、API 仕様書（Swagger UI）を自動で作る
	implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:$springdocVersion")
	// 画像を AWS S3 に置く。sts は、権限をしぼった IAM ロールとして S3 を使うために要る
	implementation(platform("software.amazon.awssdk:bom:$awsSdkVersion"))
	implementation("software.amazon.awssdk:s3")
	runtimeOnly("software.amazon.awssdk:sts")
	runtimeOnly("org.postgresql:postgresql")
	runtimeOnly("org.flywaydb:flyway-database-postgresql")

	testImplementation("org.springframework.boot:spring-boot-starter-test")
	testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
	testImplementation("org.springframework.security:spring-security-test")
	// 本物の PostgreSQL を使うテスト。テストのときだけ、Docker で使い捨ての PostgreSQL を立てる
	testImplementation("org.springframework.boot:spring-boot-testcontainers")
	testImplementation("org.testcontainers:testcontainers-junit-jupiter")
	testImplementation("org.testcontainers:testcontainers-postgresql")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile> {
	options.encoding = "UTF-8"
}

tasks.withType<Test> {
	useJUnitPlatform()
	// 飛ばしたテストと失敗したテストは、名前をログに出す（失敗したときは理由も全部出す）
	testLogging {
		events(TestLogEvent.SKIPPED, TestLogEvent.FAILED)
		exceptionFormat = TestExceptionFormat.FULL
	}
	// 最後に、何件動いて、何件成功・失敗し、何件飛ばしたかを出す
	addTestListener(object : TestListener {
		override fun beforeSuite(suite: TestDescriptor) {}
		override fun beforeTest(testDescriptor: TestDescriptor) {}
		override fun afterTest(testDescriptor: TestDescriptor, result: TestResult) {}
		override fun afterSuite(suite: TestDescriptor, result: TestResult) {
			if (suite.parent == null) {
				println("テストの結果：${result.testCount} 件（成功 ${result.successfulTestCount}、失敗 ${result.failedTestCount}、飛ばした ${result.skippedTestCount}）")
			}
		}
	})
}
