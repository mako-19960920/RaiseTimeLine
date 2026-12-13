plugins {
	// PC に Java 25 が無いときは、Gradle が初回だけ自動でダウンロードする（JAVA_HOME の Java 21 はそのまま）
	id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "raise-timeline-backend"
