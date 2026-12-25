import net.ltgt.gradle.errorprone.errorprone
import xyz.jpenilla.resourcefactory.paper.PaperPluginYaml
import xyz.jpenilla.runtask.task.AbstractRun

plugins {
    java
    `java-library`
    `maven-publish`
    id("com.gradleup.shadow") version "9.6.1"
    id("xyz.jpenilla.run-paper") version "3.2.0"
    id("com.diffplug.spotless") version "8.12.0"
    id("xyz.jpenilla.resource-factory-paper-convention") version "1.5.0"
    id("xyz.jpenilla.gremlin-gradle") version "0.0.9"
    id("org.checkerframework") version "1.0.2"
    id("net.ltgt.errorprone") version "5.2.0"
}

apply(plugin = "org.checkerframework")

group = "me.brandonli"
version = "26.3-v1.0.0"
description = "MurderRun"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://oss.sonatype.org/content/groups/public/")
    maven("https://maven.enginehub.org/repo/")
    maven("https://oss.sonatype.org/content/repositories/snapshots")
    maven("https://oss.sonatype.org/content/repositories/central")
    maven("https://hub.spigotmc.org/nexus/content/repositories/snapshots/")
    maven("https://maven.citizensnpcs.co/repo")
    maven("https://repo.md-5.net/content/groups/public/")
    maven("https://repo.dmulloy2.net/repository/public/")
    maven("https://repo.extendedclip.com/content/repositories/placeholderapi")
    maven("https://repo.codemc.io/repository/maven-releases/")
    maven("https://repo.alessiodp.com/releases/")
    maven("https://repo.nexomc.com/releases")
    maven("https://repo.nexomc.com/snapshots")
    maven("https://repo.codemc.io/repository/maven-releases/")
    maven("https://jitpack.io")
    maven("https://mvn.lib.co.nz/public")
    maven("https://repo.momirealms.net/releases/")
}

val runtimeDeps = listOf(
    libs.cloudAnnotations,
    libs.cloudPaper,
    libs.cloudMinecraftExtras,
    libs.commodore,
    libs.fastboard,
    libs.bstatsBukkit,
    libs.hibernateCore,
    libs.h2,
    libs.byteBuddy,
    libs.byteBuddyAgent,
    libs.classGraph,
    libs.triumphGui
)

configurations {
    named("compileOnly") {
        extendsFrom(configurations.getByName("runtimeDownload"))
    }
    named("testImplementation") {
        extendsFrom(configurations.getByName("runtimeDownload"))
    }
}

dependencies {

    // Annotation Processors
    annotationProcessor(libs.cloudAnnotations)
    errorprone(libs.errorproneCore)

    // Implementation Dependencies
    implementation(libs.gremlinRuntime)
    runtimeDeps.forEach(::runtimeDownload)

    // Provided Dependencies
    compileOnly(libs.paperApi)
    compileOnly(libs.fastutil)
    compileOnly(libs.nettyAll)
    compileOnly(libs.placeholderapi)
    compileOnly(libs.libsDisguises)
    compileOnly(libs.worldeditCore)
    compileOnly(libs.worldeditBukkit)
    compileOnly(libs.partiesApi)
    compileOnly(libs.citizensMain) {
        exclude(
            group = "*",
            module = "*"
        )
    }
    compileOnly(libs.nexo)
    compileOnly(libs.craftEngineCore)
    compileOnly(libs.craftEngineBukkit)
    compileOnly(libs.creativeSerializerMinecraft)
    compileOnly(libs.packetEvents)
    compileOnly(libs.vaultApi) {
        exclude(group = "org.bukkit", module = "bukkit")
    }

    // Testing Dependencies
    testImplementation(libs.paperApi)
    testImplementation(libs.worldeditCore)
    testImplementation(libs.worldeditBukkit)
    testImplementation(libs.nettyAll)
    testImplementation(libs.fastutil)
    testImplementation(libs.mockBukkit)
    testImplementation(libs.citizensMain) {
        exclude(
            group = "*",
            module = "*"
        )
    }
    testImplementation(platform(libs.junitBom))
    testImplementation(libs.junitJupiter)
    testRuntimeOnly(libs.junitPlatformLauncher)
    testImplementation(libs.creativeSerializerMinecraft)
    testImplementation(libs.creativeApi)
    runtimeDeps.forEach(::testImplementation)
}

val targetJavaVersion = 25
java {
    val javaVersion = JavaVersion.toVersion(targetJavaVersion)
    val language = JavaLanguageVersion.of(targetJavaVersion)
    sourceCompatibility = javaVersion
    targetCompatibility = javaVersion
    toolchain.languageVersion.set(language)
}

tasks.withType<AbstractRun>().configureEach {
    javaLauncher.set(javaToolchains.launcherFor {
        vendor = JvmVendorSpec.JETBRAINS
        languageVersion = JavaLanguageVersion.of(targetJavaVersion)
    })
    jvmArgs("-Xmx2040m", "-XX:+AllowEnhancedClassRedefinition", "-XX:+AllowRedefinitionToAddDeleteMethods")
}

configurations.all {
    resolutionStrategy {
        force(libs.guava)
        force(libs.gson)
    }
}

val windows = System.getProperty("os.name").lowercase().contains("windows")

val zipPack = tasks.register<Zip>("zipPack") {
    from("./resourcepack")
    archiveFileName.set("pack.zip")
    destinationDirectory.set(layout.buildDirectory.dir("tmp/pack"))
}

val zipDemo = tasks.register<Zip>("zipDemo") {
    from("./demo-setup")
    archiveFileName.set("demo-setup.zip")
    destinationDirectory.set(layout.buildDirectory.dir("tmp/demo-setup"))
}

paperPluginYaml {
    name = "MurderRun"
    version = "${project.version}"
    description = "Pulse's MurderRun Plugin"
    authors = listOf("PulseBeat_02")
    apiVersion = "26.3"
    prefix = "Murder Run"
    main = "me.brandonli.murderrun.MurderRun"
    loader = "me.brandonli.murderrun.MurderRunLoader"
    dependencies.server("WorldEdit", PaperPluginYaml.Load.BEFORE, false)
    dependencies.server("Citizens", PaperPluginYaml.Load.BEFORE, false)
    dependencies.server("packetevents", PaperPluginYaml.Load.BEFORE, false)
    dependencies.server("LibsDisguises", PaperPluginYaml.Load.BEFORE, false)
    dependencies.server("PlaceholderAPI", PaperPluginYaml.Load.BEFORE, false)
    dependencies.server("Parties", PaperPluginYaml.Load.BEFORE, false)
    dependencies.server("Vault", PaperPluginYaml.Load.BEFORE, false)
    dependencies.server("Nexo", PaperPluginYaml.Load.BEFORE, false)
    dependencies.server("CraftEngine", PaperPluginYaml.Load.BEFORE, false)
}

tasks {

    shadowJar {
        relocate("xyz.jpenilla", "me.brandonli.murderrun.libraries")
    }

    withType<Test> {
        useJUnitPlatform()
    }

    withType<JavaCompile>().configureEach {
        val set = setOf("-parameters", "-Xlint:deprecation", "-Xlint:unchecked")
        options.compilerArgs.addAll(set)
        options.encoding = "UTF-8"
        options.release.set(targetJavaVersion)
        options.isFork = true
        options.forkOptions.memoryMaximumSize = "4g"
        options.compilerArgs.addAll(listOf("-Xmaxerrs", "1000"))
        options.errorprone.option("UnusedMethod:ExemptingMethodAnnotations", "org.bukkit.event.EventHandler")
        options.forkOptions.jvmArgs = (options.forkOptions.jvmArgs ?: mutableListOf()).apply {
            // Checker Framework Gradle Plugin forgot to include this argument for latest Checker Framework versions
            // See https://github.com/typetools/checker-framework/issues/7241
            // See https://github.com/kelloggm/checkerframework-gradle-plugin/blob/fe79a94a8399d097cf3e2e3e2ab0626e46bfbd4f/src/main/groovy/org/checkerframework/gradle/plugin/CheckerFrameworkPlugin.groovy#L384
            add("--add-exports=jdk.compiler/com.sun.tools.javac.parser=ALL-UNNAMED")
        }
    }

    assemble {
        dependsOn("shadowJar")
    }

    runServer {
        downloadPlugins {
            // LibsDisguises supports 26.3 since 26.9.24, but its CI moved from ci.md-5.net to ci.lib.co.nz.
            // Until a stable artifact URL is wired in here, drop the jar into run/plugins manually.
            url("https://cdn.modrinth.com/data/lKEzGugV/versions/pIvQcXW8/PlaceholderAPI-2.12.3.jar")
            url("https://cdn.modrinth.com/data/rHRYOOoq/versions/yBAIVDGP/Parties-3.2.9.jar")
            url("https://github.com/MilkBowl/Vault/releases/download/1.7.3/Vault.jar")
        }
        systemProperty("murderrun.development.tools", true)
        systemProperty("net.kyori.adventure.text.warnWhenLegacyFormattingDetected", false)
        minecraftVersion("26.3")
    }

    processResources {
        duplicatesStrategy = DuplicatesStrategy.INCLUDE
        filteringCharset = "UTF-8"
        dependsOn(zipPack)
        dependsOn(zipDemo)
        val zipPack = zipPack.get().archiveFile
        val zipDemo = zipDemo.get().archiveFile
        from(zipPack) {
            into("")
        }
        from(zipDemo) {
            into("")
        }
    }

    sourceSets {
        main {
            java.srcDir("src/main/java")
            resources.srcDir("src/main/resources")
        }
    }

    spotless {
        java {
            importOrder()
            removeUnusedImports()
            palantirJavaFormat().style("GOOGLE")
            licenseHeaderFile("HEADER")
        }
    }

    checkerFramework {
        version = "4.2.3"
        checkers = listOf("org.checkerframework.checker.nullness.NullnessChecker")
        extraJavacArgs = listOf(
            "-Astubs=${project.file("checker-framework")}"
        )
    }

//    fun getCurrentGitCommit(): String {
//        val stdout = ByteArrayOutputStream()
//        project.exec {
//            executable = "git"
//            args = listOf("rev-parse", "--short", "HEAD")
//            standardOutput = stdout
//        }
//        return stdout.toString().trim()
//    }

    jar {
        manifest {
            attributes("Main-Class" to "me.brandonli.murderrun.secret.Main")
//            attributes["Git-Commit"] = getCurrentGitCommit()
        }
    }
}

publishing {
    repositories {
        maven {
            name = "brandonli"
            url = uri("https://repo.brandonli.me/snapshots")
            credentials(PasswordCredentials::class)
            authentication {
                create<BasicAuthentication>("basic")
            }
        }
    }
    publications {
        create<MavenPublication>("maven") {
            groupId = "me.brandonli"
            artifactId = project.name
            version = "${rootProject.version}"
            from(components["java"])
        }
    }
}
