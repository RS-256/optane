plugins {
    id("net.fabricmc.fabric-loom-remap")
}

apply(from = rootProject.file("gradle/common.gradle.kts"))

dependencies {
    minecraft("com.mojang:minecraft:${sc.current.version}")
    mappings(loom.officialMojangMappings())
    modImplementation("net.fabricmc:fabric-loader:${property("deps.fabric_loader")}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${property("deps.fabric_api")}")
    modImplementation("com.terraformersmc:modmenu:${property("deps.modmenu")}") { isTransitive = false }

    val sodium = "maven.modrinth:sodium:NFkjnzWE"
    if (providers.gradleProperty("terrain").isPresent) modImplementation(sodium) else modCompileOnly(sodium)

    if (providers.gradleProperty("irisTrial").orNull == project.name) {
        val dir = rootProject.file("build/iris-test/${project.name}")
        modRuntimeOnly(files(dir.resolve("iris.jar")))
        runtimeOnly(fileTree(dir.resolve("libs")) { include("*.jar") })
    }

    val yacl = "maven.modrinth:yacl:${property("deps.yacl")}"
    if (providers.gradleProperty("withoutYacl").isPresent) modCompileOnly(yacl) else modImplementation(yacl)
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
    runConfigs.create("clientTerrain") {
        client()
        source(sourceSets.test.get())
        isIdeConfigGenerated = false
        runDir("build/clientTerrain")
        property("optane.terrain", "true")
    }
    runConfigs.create("clientBenchmark") {
        client()
        source(sourceSets.test.get())
        isIdeConfigGenerated = false
        runDir("build/clientBenchmark")
        property("optane.benchmark", "true")
        property("optane.countLookups", providers.gradleProperty("countLookups").isPresent.toString())
    }
}
