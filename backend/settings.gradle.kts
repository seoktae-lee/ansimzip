// JDK 21이 없으면 Gradle이 자동으로 내려받는다 (~/.gradle/jdks).
// 팀원이 Java를 따로 설치하거나 버전을 맞출 필요가 없다.
plugins {
	id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "ansimzip"
