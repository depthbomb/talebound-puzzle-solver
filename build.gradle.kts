import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

plugins {
    alias(libs.plugins.versions)
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.shadow)
}

group = "com.caprinelogic.talebound"
version = "1.2.0"

repositories {
    mavenCentral()
}

kotlin {
    jvmToolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
        vendor.set(JvmVendorSpec.AMAZON)
    }
}

dependencies {
    implementation(libs.kotlinx.collections.immutable)
    implementation(libs.swt.win32) {
        isTransitive = false // The platform jar contains both the SWT classes and their native libraries.
    }
}

val entryPoint = "com.caprinelogic.talebound.MainKt"
val nativeAccess = "--enable-native-access=ALL-UNNAMED"
val appJava = javaToolchains.launcherFor(java.toolchain)

abstract class BuildTimestamp : ValueSource<String, ValueSourceParameters.None> {
    override fun obtain(): String = OffsetDateTime.now().format(DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss xxx"))
}

val buildInfo = tasks.register<WriteProperties>("generateBuildInfo") {
    description = "Records build info to be displayed in the About window."
    destinationFile.set(layout.buildDirectory.file("generated/about/talebound-build.properties"))
    property("version", project.version.toString())
    property("buildDate", providers.of(BuildTimestamp::class) {})

    val jdk = appJava.get().metadata
    property("jdk", "${jdk.vendor} ${jdk.javaRuntimeVersion}")

    val commit = if (rootProject.file(".git").exists()) {
        try {
            providers.exec {
                workingDir(rootProject.projectDir)
                commandLine("git", "rev-parse", "--verify", "HEAD")
                isIgnoreExitValue = true
            }.standardOutput.asText.get().trim()
        } catch (error: GradleException) {
            logger.info("Git revision is unavailable.", error)
            "INDEV"
        }
    } else {
        "INDEV"
    }
    property("commit", commit)
}

tasks.processResources {
    from(buildInfo)
}

tasks.register<JavaExec>("run") {
    description = "Starts the puzzle solver."
    group = "application"
    mainClass.set(entryPoint)
    classpath = sourceSets.main.get().runtimeClasspath
    javaLauncher.set(appJava)
    jvmArgs(nativeAccess)
}

tasks.shadowJar {
    manifest.attributes("Main-Class" to entryPoint, "Enable-Native-Access" to "ALL-UNNAMED")
    exclude("META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA")
    // The Win32 UI uses SWT directly. Only its optional AWT bridge needs java.desktop.
    exclude("org/eclipse/swt/awt/**", "swt-awt-win32-*.dll")
    sourceSetsClassesDirs.setFrom(sourceSets.main.get().output.classesDirs.filter { it.isDirectory })
    minimize {
        // SWT resolves widget and accessibility classes from native callbacks.
        exclude(dependency("org.eclipse.platform:org.eclipse.swt.win32.win32.x86_64:.*"))
    }
    filesMatching("META-INF/*.kotlin_module") {
        duplicatesStrategy = DuplicatesStrategy.INCLUDE
    }
}

val packageInput = tasks.register<Sync>("prepareJpackageInput") {
    description = "Stages the application JAR, SWT native libraries and license for jpackage."
    val appJar = tasks.shadowJar.flatMap { it.archiveFile }
    from(appJar) { rename { "talebound.jar" } }
    from(zipTree(appJar)) { include("*.dll") }
    from("LICENSE")
    into(layout.buildDirectory.dir("jpackage/input"))
}

abstract class CreateImage : Exec() {
    @get:Inject
    abstract val files: FileSystemOperations
}

val runtimeDir = layout.buildDirectory.dir("jpackage/runtime")
val linkRuntime = tasks.register<CreateImage>("jlinkRuntime") {
    group = "distribution"
    description = "Links the Windows runtime independently of application code."
    val jdk = appJava.get().metadata
    val runtime = runtimeDir.get().asFile
    val options = listOf(
        "--add-modules", "java.base",
        "--strip-native-commands",
        "--strip-debug",
        "--no-man-pages",
        "--no-header-files",
        "--compress=zip-9",
        "--exclude-files=glob:**/jvm.lib",
    )

    inputs.property("jdk", jdk.javaRuntimeVersion)
    inputs.property("options", options)
    inputs.file(jdk.installationPath.file("jmods/java.base.jmod"))
    outputs.dir(runtimeDir)

    executable(jdk.installationPath.file("bin/jlink.exe"))
    args(options)
    args("--output", runtime)
    doFirst { files.delete { delete(runtime) } }
}

val appName = project.name
val distributionsDir = layout.buildDirectory.dir("distributions")
val imageDir = distributionsDir.map { it.dir(appName) }
val packageImage = tasks.register<CreateImage>("jpackage") {
    group = "distribution"
    description = "Creates a Windows x64 application image with a bundled runtime."
    val jdk = appJava.get().metadata
    val input = packageInput.map { it.destinationDir }
    val icon = layout.projectDirectory.file("src/main/resources/icons/app/icon.ico")

    inputs.file(icon)
    inputs.dir(input)
    inputs.files(linkRuntime)
    inputs.property("jdk", jdk.javaRuntimeVersion)
    inputs.property("appVersion", project.version.toString())
    outputs.dir(imageDir)

    val image = imageDir.get().asFile
    executable(jdk.installationPath.file("bin/jpackage.exe"))
    args(
        "--type", "app-image",
        "--name", appName,
        "--app-version", project.version,
        "--vendor", "Caprine Logic",
        "--icon", icon.asFile,
        "--input", input.get(),
        "--main-jar", "talebound.jar",
        "--dest", image.parentFile,
        "--runtime-image", runtimeDir.get().asFile,
        "--java-options", nativeAccess,
        "--java-options", $$"-Dswt.library.path=$APPDIR",
    )
    doFirst { files.delete { delete(image) } }
}

val distZip = tasks.register<Zip>("distZip") {
    description = "Archives the Windows application and its bundled runtime."
    group = "distribution"
    dependsOn(packageImage)
    from(imageDir) { into(appName) }
    archiveClassifier.set("windows-x64")
    destinationDirectory.set(distributionsDir)
}

tasks.assemble { dependsOn(distZip) }
