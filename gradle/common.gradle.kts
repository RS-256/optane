val modId = property("mod.id").toString()
val modVersion = property("mod.version").toString()
val minecraftVersion = project.name
val remap = minecraftVersion == "1.21.11"
val javaVersion = if (remap) 21 else 25

group = property("mod.group").toString()
version = "$modVersion+$minecraftVersion"

repositories {
    maven("https://maven.quiltmc.org/repository/release/") {
        content { includeGroup("org.quiltmc.parsers") }
    }
    maven("https://maven.terraformersmc.com/releases/") {
        content { includeGroup("com.terraformersmc") }
    }
    maven("https://api.modrinth.com/maven") {
        content { includeGroup("maven.modrinth") }
    }
}

configure<JavaPluginExtension> {
    withSourcesJar()
    sourceCompatibility = JavaVersion.toVersion(javaVersion)
    targetCompatibility = JavaVersion.toVersion(javaVersion)
}

dependencies {
    // Loom's development classpath does not expand YACL's nested libraries.
    if (!providers.gradleProperty("withoutYacl").isPresent) {
        "runtimeOnly"("org.quiltmc.parsers:gson:0.2.1")
        "runtimeOnly"("com.twelvemonkeys.imageio:imageio-webp:3.12.0")
    }
    "testImplementation"("org.junit.jupiter:junit-jupiter:5.13.4")
    "testRuntimeOnly"("org.junit.platform:junit-platform-launcher:1.13.4")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = javaVersion
}

tasks.named<ProcessResources>("processResources") {
    val props = mapOf(
        "id" to modId,
        "name" to project.property("mod.name"),
        "version" to modVersion,
        "minecraft" to minecraftVersion,
        "java" to javaVersion,
        "loader" to project.property("deps.fabric_loader")
    )
    inputs.properties(props)
    filesMatching("fabric.mod.json") { expand(props) }
}

val baseName = "$modId-v$modVersion-mc$minecraftVersion"
val binary = tasks.named<AbstractArchiveTask>(if (remap) "remapJar" else "jar") {
    archiveFileName.set("$baseName.jar")
}
val sources = tasks.named<AbstractArchiveTask>(if (remap) "remapSourcesJar" else "sourcesJar") {
    archiveFileName.set("$baseName-sources.jar")
}

tasks.named<Test>("test") {
    useJUnitPlatform()
    // Loaded by Fabric only. JUnit discovery would resolve the optional Sodium types.
    exclude("**/terrain/mixin/**")
    val jarFile = binary.flatMap { it.archiveFile }
    inputs.file(jarFile)
    systemProperty("optane.test.jar", jarFile.get().asFile.absolutePath)
    systemProperty("optane.test.minecraft", minecraftVersion)
}

fun collect(suffix: String, directory: String, vararg outputs: TaskProvider<AbstractArchiveTask>) {
    tasks.register<Copy>("buildAndCollect$suffix") {
        group = "build"
        dependsOn("build")
        outputs.forEach { from(it.flatMap { task -> task.archiveFile }) }
        into(rootProject.layout.buildDirectory.dir("libs/$modVersion/$directory"))
    }
}
collect("", "", binary, sources)
collect("Remapped", "remapped", binary)
collect("Sources", "sources", sources)
