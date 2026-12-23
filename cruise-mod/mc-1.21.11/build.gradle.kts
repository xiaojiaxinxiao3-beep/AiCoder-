plugins {
    alias(libs.plugins.fabric.loom)
}

val archivesBaseName = providers.gradleProperty("archives_base_name").get()
val mavenGroup = providers.gradleProperty("maven_group").get()

base {
    archivesName = archivesBaseName
    version = libs.versions.mod.version.get()
    group = mavenGroup
}

dependencies {
    minecraft(libs.minecraft)
    // Mojang's own names, the same ones 26.x ships with, so the shared sources compile unchanged
    mappings(loom.officialMojangMappings())
    modImplementation(libs.fabric.loader)
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(libs.versions.jdk.get().toInt()))
    }
}

// Nearly all of the mod is shared between Minecraft versions; this project only adds Compat.java
sourceSets {
    main {
        java.srcDir("../common/src/main/java")
        resources.srcDir("../common/src/main/resources")
    }
}

tasks {
    processResources {
        val propertyMap = mapOf(
            "version" to project.version,
            "minecraft_version" to libs.versions.minecraft.get(),
            "jdk_version" to libs.versions.jdk.get(),
        )

        inputs.properties(propertyMap)
        filesMatching("fabric.mod.json") {
            expand(propertyMap)
        }
    }

    remapJar {
        // The file players download: AiCoder鞘翅巡航獨立版-<minecraft>.jar
        archiveFileName = "AiCoder\u9798\u7fc5\u5de1\u822a\u7368\u7acb\u7248-${libs.versions.minecraft.get()}.jar"
    }

    withType<JavaCompile>().configureEach {
        options.compilerArgs.addAll(listOf("-Xlint:deprecation", "-Xlint:unchecked"))
    }
}
