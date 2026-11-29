plugins {
    id("io.papermc.paperweight.userdev")
}

dependencies {
    paperweight.paperDevBundle(libs.versions.paper.api)

    compileOnly(libs.datafixerupper)
    implementation(libs.sparrow.reflection)
}

tasks {
    shadowJar {
        archiveClassifier = ""
        archiveFileName = "sparrow-sync-proxy.jarinjar"
        relocate("net.momirealms.sparrow.reflection", "net.momirealms.sparrow.sync.libraries.reflection")
    }
}