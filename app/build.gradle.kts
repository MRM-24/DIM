import java.io.File
import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

fun firstNonBlank(vararg values: String?): String =
  values.firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty()

val keystoreProperties = Properties()
val keystorePropsFile = rootProject.file("keystore.properties")
if (keystorePropsFile.exists()) {
  val text = keystorePropsFile.readText(Charsets.UTF_8).removePrefix("\uFEFF")
  text.reader().use { keystoreProperties.load(it) }
}

val releaseStorePath =
  firstNonBlank(
    keystoreProperties.getProperty("storeFile"),
    System.getenv("DIM_KEYSTORE_PATH"),
    System.getenv("KEYSTORE_FILE"),
  )
val releaseStorePassword =
  firstNonBlank(
    keystoreProperties.getProperty("storePassword"),
    System.getenv("DIM_KEYSTORE_PASSWORD"),
    System.getenv("KEYSTORE_PASSWORD"),
  )
val releaseKeyAlias =
  firstNonBlank(
    keystoreProperties.getProperty("keyAlias"),
    System.getenv("DIM_KEY_ALIAS"),
    System.getenv("KEY_ALIAS"),
  )
val releaseKeyPassword =
  firstNonBlank(
    keystoreProperties.getProperty("keyPassword"),
    System.getenv("DIM_KEY_PASSWORD"),
    System.getenv("KEY_PASSWORD"),
  )
val resolvedKeystoreFile =
  if (releaseStorePath.isNotBlank()) {
    val candidate = File(releaseStorePath)
    if (candidate.isAbsolute) candidate else rootProject.file(releaseStorePath)
  } else {
    null
  }
val hasReleaseSigning =
  resolvedKeystoreFile != null &&
    resolvedKeystoreFile.exists() &&
    releaseStorePassword.isNotBlank() &&
    releaseKeyAlias.isNotBlank() &&
    releaseKeyPassword.isNotBlank()

android {
  namespace = "com.dim.android"
  compileSdk = 36

  defaultConfig {
    applicationId = "com.dim.android"
    minSdk = 26
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"
  }

  signingConfigs {
    if (hasReleaseSigning) {
      create("release") {
        storeFile = resolvedKeystoreFile!!
        storePassword = releaseStorePassword
        keyAlias = releaseKeyAlias
        keyPassword = releaseKeyPassword
      }
    }
  }

  buildTypes {
    release {
      if (hasReleaseSigning) {
        signingConfig = signingConfigs.getByName("release")
      }
      isMinifyEnabled = true
      isShrinkResources = true
      isDebuggable = false
      vcsInfo { include = false }
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  buildFeatures {
    compose = true
    aidl = false
    buildConfig = true
    shaders = false
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  jvmToolchain(17)
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.datastore.preferences)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.okhttp)

  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)

  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests: jUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  // Instrumented tests: jUnit rules and runners
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

  // Navigation
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)
}

base {
  archivesName.set("DIM")
}
