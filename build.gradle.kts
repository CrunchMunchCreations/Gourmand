plugins {
    alias(libs.plugins.kotlin)
    alias(libs.plugins.fabric.loom)
    `maven-publish`
}

group = "xyz.crunchmunch.mods"
version = "1.1.3"

base {
    archivesName.set("gourmand")
}

loom {
    accessWidenerPath = file("src/main/resources/gourmand.accesswidener")
}

repositories {
    mavenCentral()
    mavenLocal()

    maven("https://jitpack.io")
}

dependencies {
    minecraft(libs.minecraft)

    implementation(libs.fabric.loader)
    implementation(libs.fabric.api)

    implementation(libs.fabric.kotlin)
    api(libs.brigadier.kotlin)
    include(libs.brigadier.kotlin)

    implementation("com.ptsmods:devlogin:3.5.1:fabric") // bruhhhhhhhhhhhhhhh
}

tasks {
    processResources {
        filteringCharset = "UTF-8" // We want UTF-8 for everything
        var props = mapOf(
            "version" to project.version,
            "loader_version" to libs.versions.fabric.loader.get(),
            "fabric_version" to libs.versions.fabric.api.get(),
            "minecraft_version" to libs.versions.minecraft.get(),
            "kotlin_loader_version" to libs.versions.fabric.kotlin.get(),
        )
        inputs.properties(props)
        filesMatching("fabric.mod.json") {
            expand(props)
        }
    }
}
