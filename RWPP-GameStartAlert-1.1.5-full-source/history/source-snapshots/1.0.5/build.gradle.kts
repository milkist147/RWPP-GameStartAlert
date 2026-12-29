plugins {
    java
}

repositories { mavenCentral() }

java {
    toolchain { languageVersion.set(JavaLanguageVersion.of(17)) }
}

dependencies {
    compileOnly(files("libs/rwpp-2.2.0-api.jar"))
    compileOnly(files("libs/rwml-1.0.5-game-lib.jar"))
    compileOnly(files("libs/compose-signature-stubs.jar"))
}

tasks.jar {
    archiveBaseName.set("游戏开始提示器")
    archiveVersion.set("1.0.5")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}
