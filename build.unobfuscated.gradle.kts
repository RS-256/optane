plugins {
    id("net.fabricmc.fabric-loom")
}

apply(from = rootProject.file("gradle/common.gradle.kts"))

dependencies {
    minecraft("com.mojang:minecraft:${sc.current.version}")
    implementation("net.fabricmc:fabric-loader:${property("deps.fabric_loader")}")
    implementation("net.fabricmc.fabric-api:fabric-api:${property("deps.fabric_api")}")
    implementation("com.terraformersmc:modmenu:${property("deps.modmenu")}") { isTransitive = false }

    val yacl = "maven.modrinth:yacl:${property("deps.yacl")}"
    if (providers.gradleProperty("withoutYacl").isPresent) {
        compileOnly(yacl)
        testCompileOnly(yacl)
    } else {
        implementation(yacl)
    }
}

loom {
    fabricModJsonPath = rootProject.file("src/main/resources/fabric.mod.json")
    runConfigs.named("client") {
        isIdeConfigGenerated = true
    }
    runConfigs.create("clientSmoke") {
        client()
        source(sourceSets.test.get())
        isIdeConfigGenerated = false
        runDir("build/clientSmoke")
        property("optane.test.yacl", (!providers.gradleProperty("withoutYacl").isPresent).toString())
    }
    runConfigs.create("clientBenchmark") {
        client()
        source(sourceSets.test.get())
        isIdeConfigGenerated = false
        runDir("build/clientBenchmark")
        property("fabric.client.gametest", "true")
        property("optane.countLookups", providers.gradleProperty("countLookups").isPresent.toString())
    }
}
