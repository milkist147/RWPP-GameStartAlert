plugins {
    java
}

java {
    toolchain { languageVersion.set(JavaLanguageVersion.of(17)) }
}

dependencies {
    compileOnly(files("libs/rwpp-2.2.2-api.jar"))
    compileOnly(files("libs/rwml-1.0.5-game-lib.jar"))
}

repositories { mavenCentral() }

tasks.jar {
    archiveBaseName.set("RWPP-GameStartAlert")
    archiveVersion.set("1.0.8")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}
