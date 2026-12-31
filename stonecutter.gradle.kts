plugins {
    id("dev.kikugie.stonecutter")
    id("net.fabricmc.fabric-loom") version "1.19.7" apply false
    id("net.fabricmc.fabric-loom-remap") version "1.19.7" apply false
}

stonecutter active "26.4.1"

// Serialize game launches even when a caller requests parallel Gradle execution.
abstract class ClientSlot : BuildService<BuildServiceParameters.None>
val clientSlot = gradle.sharedServices.registerIfAbsent("optaneClient", ClientSlot::class) {
    maxParallelUsages.set(1)
}
subprojects {
    tasks.matching { it.name == "runClient" || it.name == "runClientSmoke" }.configureEach {
        usesService(clientSlot)
    }
}

tasks.register("runClientCurrentVersion") {
    group = "run"
    dependsOn(":${requireNotNull(sc.active).version}:runClient")
}

tasks.register("buildReleaseRemapped") {
    group = "build"
    dependsOn(subprojects.map { "${it.path}:buildAndCollectRemapped" })
}
