import com.android.build.api.artifact.ArtifactTransformationRequest
import com.android.build.api.artifact.SingleArtifact
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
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
    // Supports Android 14+ (API 34+) with enhanced Live Updates on Android 16/17 (API 36+).
    // compileSdk/targetSdk stay at 36; Android 17 runs API-36 packages unchanged.
    minSdk = 34
    targetSdk = 36
    versionCode = 15
    versionName = "4.2.0"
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
  }

  // Keep only English resources from libraries (the app UI is English only).
  androidResources {
    localeFilters += "en"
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
    val releaseVersion = android.defaultConfig.versionName ?: "4.2.0"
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

  // Home screen flight widget ($0)
  implementation(libs.androidx.glance.appwidget)
  implementation(libs.androidx.glance.material3)

  // On-device Ticket OCR & Boarding Pass Barcode Scanning (IATA BCBP)
  implementation(libs.mlkit.text.recognition)
  implementation(libs.mlkit.barcode.scanning)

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
