import com.android.build.api.artifact.ArtifactTransformationRequest
import com.android.build.api.artifact.SingleArtifact
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.provider.Property
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

abstract class RenameReleaseApkTask : DefaultTask() {
  @get:InputDirectory
  @get:PathSensitive(PathSensitivity.RELATIVE)
  abstract val inputDir: DirectoryProperty

  @get:OutputDirectory
  abstract val outputDir: DirectoryProperty

  @get:Input
  abstract val targetFileName: Property<String>

  @get:Internal
  abstract val transformationRequest: Property<ArtifactTransformationRequest<RenameReleaseApkTask>>

  @TaskAction
  fun renameApk() {
    val dstDir = outputDir.get().asFile
    val desiredName = targetFileName.get()
    transformationRequest.get().submit(this) { builtArtifact ->
      val sourceApk = File(builtArtifact.outputFile)
      val targetApk = File(dstDir, desiredName)
      targetApk.parentFile?.mkdirs()
      sourceApk.copyTo(targetApk, overwrite = true)
      targetApk
    }
  }
}

abstract class RotateSignGithubReleaseApkTask : DefaultTask() {
  @get:InputDirectory
  @get:PathSensitive(PathSensitivity.RELATIVE)
  abstract val inputDir: DirectoryProperty

  @get:OutputDirectory
  abstract val outputDir: DirectoryProperty

  @get:InputDirectory
  @get:PathSensitive(PathSensitivity.NONE)
  abstract val sdkDirectory: DirectoryProperty

  @get:Input
  abstract val rootProjectPath: Property<String>

  @get:Optional
  @get:InputFile
  @get:PathSensitive(PathSensitivity.NONE)
  abstract val lineageFile: RegularFileProperty

  @get:Optional
  @get:InputFile
  @get:PathSensitive(PathSensitivity.NONE)
  abstract val keystorePropertiesFile: RegularFileProperty

  @get:Internal
  abstract val transformationRequest: Property<ArtifactTransformationRequest<RotateSignGithubReleaseApkTask>>

  @TaskAction
  fun rotateAndSignApk() {
    val dstDir = outputDir.get().asFile
    val lineage = lineageFile.orNull?.asFile
    val propsFile = keystorePropertiesFile.orNull?.asFile
    val shouldRotate = lineage != null && lineage.isFile && propsFile != null && propsFile.isFile

    transformationRequest.get().submit(this) { builtArtifact ->
      val sourceApk = File(builtArtifact.outputFile)
      val targetApk = File(dstDir, sourceApk.name)
      targetApk.parentFile?.mkdirs()
      sourceApk.copyTo(targetApk, overwrite = true)

      if (!shouldRotate) {
        logger.lifecycle("SkyPulse v3.1 rotation skipped (skypulse.lineage or keystore.properties not present).")
        return@submit targetApk
      }

      val props = Properties().apply { propsFile!!.inputStream().use { load(it) } }
      val storeFileProp = props.getProperty("storeFile")?.trim().orEmpty()
      val keyAlias = props.getProperty("keyAlias")?.trim().orEmpty()
      val storePass = props.getProperty("storePassword").orEmpty()
      val keyPass = props.getProperty("keyPassword").orEmpty()
      if (storeFileProp.isEmpty() || keyAlias.isEmpty() || storePass.isEmpty() || keyPass.isEmpty()) {
        throw IllegalStateException("keystore.properties is missing required signing fields.")
      }
      val rawStoreFile = File(storeFileProp)
      val keystoreFile = if (rawStoreFile.isAbsolute) rawStoreFile else File(rootProjectPath.get(), storeFileProp)
      if (!keystoreFile.isFile) {
        throw IllegalStateException("Release keystore not found at configured storeFile path.")
      }

      val buildToolsDir = File(sdkDirectory.get().asFile, "build-tools")
      val isWindows = System.getProperty("os.name").orEmpty().lowercase().contains("win")
      val apksignerName = if (isWindows) "apksigner.bat" else "apksigner"
      val zipalignName = if (isWindows) "zipalign.exe" else "zipalign"
      val latestBuildTools = buildToolsDir.listFiles()
        ?.filter { it.isDirectory && File(it, apksignerName).isFile }
        ?.maxByOrNull { dir ->
          dir.name.split('.').mapNotNull { it.toIntOrNull() }
            .let { parts -> parts.getOrElse(0) { 0 } * 1_000_000 + parts.getOrElse(1) { 0 } * 1_000 + parts.getOrElse(2) { 0 } }
        }
        ?: throw IllegalStateException("Could not find $apksignerName under ${buildToolsDir.absolutePath}")

      val apksigner = File(latestBuildTools, apksignerName)
      val signCmd = listOf(
        apksigner.absolutePath,
        "sign",
        "--ks", keystoreFile.absolutePath,
        "--ks-key-alias", keyAlias,
        "--ks-pass", "env:SKYPULSE_KS_PASS",
        "--key-pass", "env:SKYPULSE_KEY_PASS",
        "--lineage", lineage!!.absolutePath,
        "--min-sdk-version", "31",
        "--rotation-min-sdk-version", "31",
        "--v1-signing-enabled", "false",
        "--v2-signing-enabled", "false",
        "--v3-signing-enabled", "true",
        "--v4-signing-enabled", "false",
        targetApk.absolutePath
      )
      runTool(
        cmd = signCmd,
        env = mapOf("SKYPULSE_KS_PASS" to storePass, "SKYPULSE_KEY_PASS" to keyPass),
        failureLabel = "apksigner v3.1 lineage sign"
      )

      val zipalign = File(latestBuildTools, zipalignName)
      if (zipalign.isFile) {
        runTool(
          cmd = listOf(zipalign.absolutePath, "-c", "-P", "16", "4", targetApk.absolutePath),
          env = emptyMap(),
          failureLabel = "zipalign 16 KB page alignment check"
        )
      }
      logger.lifecycle("Signed ${targetApk.name} with v3.1 key-rotation lineage via ${latestBuildTools.name}.")
      targetApk
    }
  }

  private fun runTool(cmd: List<String>, env: Map<String, String>, failureLabel: String) {
    val pb = ProcessBuilder(cmd).redirectErrorStream(true)
    val procEnv = pb.environment()
    env.forEach { (k, v) -> procEnv[k] = v }
    val proc = pb.start()
    val out = ByteArrayOutputStream()
    proc.inputStream.copyTo(out)
    val exit = proc.waitFor()
    if (exit != 0) {
      throw IllegalStateException("$failureLabel failed (exit $exit): ${out.toString(Charsets.UTF_8).trim()}")
    }
  }
}

android {
  namespace = "com.skypulse.flighttracker"
  compileSdk = 36

  // Optional local properties (never committed; kept in gitignored local.properties).
  val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
  }
  val githubRepoRaw = providers.gradleProperty("skypulseGithubRepo").orNull
    ?.trim()
    ?.takeIf { it.isNotEmpty() }
    ?: localProps.getProperty("skypulse.github.repo", "").trim().takeIf { it.isNotEmpty() }
    ?: runCatching {
      val gitConfig = rootProject.file(".git/config")
      if (!gitConfig.exists()) "" else {
        val text = gitConfig.readText()
        val match = Regex("""github\.com[:/]([^/\s]+/[^/\s.]+?)(?:\.git)?(?:\s|$)""").find(text)
        match?.groupValues?.get(1).orEmpty()
      }
    }.getOrDefault("")
  val githubRepo = githubRepoRaw
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

  defaultConfig {
    applicationId = "com.skypulse.flighttracker"
    // Supports Android 12+ (API 31+) with progressive enhancements on Android 13+ (LocaleManager),
    // Android 14+ (specialUse FGS & rich haptics), and Android 16/17+ (Promoted Live Updates / Now Bar).
    // compileSdk/targetSdk stay at 36; Android 17 runs API-36 packages unchanged.
    minSdk = 31
    targetSdk = 36
    versionCode = 30
    versionName = "4.4.3"
    buildConfigField("String", "DEFAULT_AIRLABS_API_KEY", "\"\"")
    buildConfigField("String", "GITHUB_REPO", "\"$githubRepo\"")

    // 64-bit ARM only: modern Android flagship devices are arm64-v8a. Drops 32-bit & x86 native libs.
    ndk {
      abiFilters += "arm64-v8a"
    }
  }

  flavorDimensions += "distribution"
  productFlavors {
    create("github") {
      dimension = "distribution"
      buildConfigField("boolean", "ENABLE_IN_APP_UPDATER", "true")
    }
    create("play") {
      dimension = "distribution"
      buildConfigField("boolean", "ENABLE_IN_APP_UPDATER", "false")
    }
    create("beta") {
      dimension = "distribution"
      applicationIdSuffix = ".beta"
      buildConfigField("boolean", "ENABLE_IN_APP_UPDATER", "false")
    }
  }

  // Keep resources strictly for the 16 supported app languages and auto-generate locales_config.xml.
  androidResources {
    localeFilters += listOf("en", "es", "fr", "de", "pt-rBR", "hi", "ml", "ja", "b+zh+Hans", "in", "ko", "it", "tr", "ar", "b+zh+Hant", "ru")
    generateLocaleConfig = true
  }

  signingConfigs {
    create("release") {
      val props = rootProject.file("keystore.properties")
      if (props.exists()) {
        val p = Properties().apply { props.inputStream().use { load(it) } }
        storeFile = rootProject.file(p.getProperty("storeFile"))
        storePassword = p.getProperty("storePassword")
        keyAlias = p.getProperty("keyAlias")
        keyPassword = p.getProperty("keyPassword")
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(
        getDefaultProguardFile("proguard-android-optimize.txt"),
        "proguard-rules.pro"
      )
      // Personal sideload builds: use real keystore if keystore.properties exists, otherwise debug key.
      signingConfig = if (rootProject.file("keystore.properties").exists()) {
        signingConfigs.getByName("release")
      } else {
        signingConfigs.getByName("debug")
      }
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
  }

  buildFeatures {
    compose = true
    aidl = false
    buildConfig = true
    shaders = false
  }

  packaging {
    jniLibs {
      // Required for Android 15+/16+ 16 KB memory page-size alignment.
      useLegacyPackaging = false
    }
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
      excludes += "/META-INF/DEPENDENCIES"
      excludes += "/META-INF/LICENSE*"
      excludes += "/META-INF/NOTICE*"
      excludes += "/META-INF/*.kotlin_module"
      excludes += "/META-INF/BCKEY.*"
    }
  }

  lint {
    abortOnError = true
    warningsAsErrors = false
  }

  testOptions {
    unitTests.isReturnDefaultValues = true
  }
}

androidComponents {
  onVariants(
    selector()
      .withFlavor("distribution" to "github")
      .withBuildType("release")
  ) { variant ->
    val releaseVersion = android.defaultConfig.versionName ?: "4.3.6"
    val taskName = "rename${variant.name.replaceFirstChar { it.uppercase() }}Apk"
    val renameTask = tasks.register<RenameReleaseApkTask>(taskName) {
      targetFileName.set("SkyPulse-v$releaseVersion-arm64-v8a.apk")
    }
    val transformationRequest = variant.artifacts.use(renameTask)
      .wiredWithDirectories(
        RenameReleaseApkTask::inputDir,
        RenameReleaseApkTask::outputDir
      )
      .toTransformMany(SingleArtifact.APK)
    renameTask.configure {
      this.transformationRequest.set(transformationRequest)
    }

    val lineageCandidate = rootProject.file("skypulse.lineage")
    val keystorePropsCandidate = rootProject.file("keystore.properties")
    val rootDirAbs = rootProject.rootDir.absolutePath
    val sdkDirProvider = androidComponents.sdkComponents.sdkDirectory
    val rotateTaskName = "rotateSign${variant.name.replaceFirstChar { it.uppercase() }}Apk"
    val rotateTask = tasks.register<RotateSignGithubReleaseApkTask>(rotateTaskName) {
      sdkDirectory.set(sdkDirProvider)
      rootProjectPath.set(rootDirAbs)
      if (lineageCandidate.isFile) {
        lineageFile.set(lineageCandidate)
      }
      if (keystorePropsCandidate.isFile) {
        keystorePropertiesFile.set(keystorePropsCandidate)
      }
    }
    val rotateTransformationRequest = variant.artifacts.use(rotateTask)
      .wiredWithDirectories(
        RotateSignGithubReleaseApkTask::inputDir,
        RotateSignGithubReleaseApkTask::outputDir
      )
      .toTransformMany(SingleArtifact.APK)
    rotateTask.configure {
      this.transformationRequest.set(rotateTransformationRequest)
    }
  }

  // Side-by-side beta test APK (com.skypulse.flighttracker.beta, NO v3.1 lineage).
  onVariants(
    selector()
      .withFlavor("distribution" to "beta")
      .withBuildType("release")
  ) { variant ->
    val releaseVersion = android.defaultConfig.versionName ?: "4.3.6"
    val taskName = "rename${variant.name.replaceFirstChar { it.uppercase() }}Apk"
    val renameTask = tasks.register<RenameReleaseApkTask>(taskName) {
      targetFileName.set("SkyPulse-v$releaseVersion-beta-arm64-v8a.apk")
    }
    val transformationRequest = variant.artifacts.use(renameTask)
      .wiredWithDirectories(
        RenameReleaseApkTask::inputDir,
        RenameReleaseApkTask::outputDir
      )
      .toTransformMany(SingleArtifact.APK)
    renameTask.configure {
      this.transformationRequest.set(transformationRequest)
    }
  }
}

kotlin {
  jvmToolchain(21)
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.core.splashscreen)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
    // Installs the bundled ART Baseline Profile (src/main/baseline-prof.txt) for faster startup & scrolling
    implementation(libs.androidx.profileinstaller)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose UI + Material 3 + Icons
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  debugImplementation(libs.androidx.compose.ui.tooling)

  // Serialization & Networking
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.okhttp)

  // Real Black/Light Vector Map (MapLibre Native Android — $0, no API key / no billing card)
  implementation(libs.maplibre.android)

  // Real backdrop frosted glass blur (Apache-2.0, $0)
  implementation(libs.haze)

  // Home screen flight widget ($0) & Play-safe scheduled Live Update wake backup
  implementation(libs.androidx.glance.appwidget)
  implementation(libs.androidx.glance.material3)
  implementation(libs.androidx.work.runtime.ktx)

  // Google Play In-App Updates API (play flavor only — zero extra permissions)
  "playImplementation"(libs.play.app.update.ktx)

  // On-device Ticket OCR & Boarding Pass Barcode Scanning (IATA BCBP)
  implementation(libs.mlkit.text.recognition)
  implementation(libs.mlkit.barcode.scanning)

  // Digital PDF text extraction (initialized lazily on Dispatchers.IO, falls back to PdfRenderer + ML Kit OCR)
  implementation(libs.pdfbox.android)

  // Aircraft photo caching (Coil 3) & offline boarding pass barcode rendering (ZXing Core)
  implementation(libs.coil.compose)
  implementation(libs.coil.network.okhttp)
  implementation(libs.zxing.core)

  // Local tests
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)
}
