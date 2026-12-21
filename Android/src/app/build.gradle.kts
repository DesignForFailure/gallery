/*
 * Copyright 2025 Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
// Modified by DesignForFailure, 2026: branding properties, legal assets task, release signing, unused dependencies removed.

import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  // Note: set apply to true to enable google-services (requires google-services.json).
  alias(libs.plugins.google.services) apply false
  alias(libs.plugins.kotlin.android)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.protobuf)
  alias(libs.plugins.hilt.application)
  alias(libs.plugins.oss.licenses)
  alias(libs.plugins.ksp)
  kotlin("kapt")
}

// Product name, application id and source location come from branding.properties, the single
// place to rename this fork.
val branding =
  Properties().apply { file("branding.properties").inputStream().use { load(it) } }
val productName: String = branding.getProperty("product_name")
val productApplicationId: String = branding.getProperty("application_id")
val productSourceRepository: String = branding.getProperty("source_repository")
// The home screen shows the name on two lines: everything before the last space, then the rest.
val productNameLine1: String = productName.substringBeforeLast(' ', "")
val productNameLine2: String = productName.substringAfterLast(' ')

// The commit this build was made from, shown in the licenses screen so that the source offer can be
// matched to the app. "unknown" when the build does not run in a git checkout.
val buildCommit: String =
  try {
    val process =
      ProcessBuilder("git", "rev-parse", "HEAD")
        .directory(rootDir)
        .redirectErrorStream(true)
        .start()
    val out = process.inputStream.bufferedReader().readText().trim()
    if (process.waitFor() == 0 && out.matches(Regex("[0-9a-f]{40}"))) out else "unknown"
  } catch (e: Exception) {
    "unknown"
  }

// Legal texts that every APK must carry: the license texts, NOTICE and the source offer are copied
// from the repository root into the assets (legal/), where the "About and licenses" screen reads them.
abstract class GenerateLegalAssets : DefaultTask() {
  @get:InputFiles abstract val legalFiles: ConfigurableFileCollection

  @get:OutputDirectory abstract val outputDir: DirectoryProperty

  @TaskAction
  fun generate() {
    val dest = outputDir.get().asFile.resolve("legal")
    dest.deleteRecursively()
    dest.mkdirs()
    legalFiles.files.forEach { it.copyTo(dest.resolve(it.name)) }
  }
}

val repoRoot = rootDir.resolve("../..").canonicalFile
val generateLegalAssets by
  tasks.registering(GenerateLegalAssets::class) {
    legalFiles.from(repoRoot.resolve("NOTICE"), repoRoot.resolve("SOURCE_OFFER.txt"))
    legalFiles.from(fileTree(repoRoot.resolve("LICENSES")) { include("*.txt") })
  }

android {
  namespace = "com.google.ai.edge.gallery"
  compileSdk { this.version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    applicationId = productApplicationId
    minSdk = 31
    targetSdk = 37
    versionCode = 36
    versionName = "1.0.16"

    // Needed for HuggingFace auth workflows.
    // Use the scheme of the "Redirect URLs" in HuggingFace app.
    manifestPlaceholders["appAuthRedirectScheme"] =
        "REPLACE_WITH_YOUR_REDIRECT_SCHEME_IN_HUGGINGFACE_APP"
    manifestPlaceholders["applicationName"] = "com.google.ai.edge.gallery.GalleryApplication"
    manifestPlaceholders["appIcon"] = "@mipmap/ic_launcher"

    resValue("string", "app_name", productName)
    resValue("string", "app_name_first_part", productNameLine1)
    resValue("string", "app_name_second_part", productNameLine2)
    buildConfigField("String", "SOURCE_REPOSITORY", "\"$productSourceRepository\"")
    buildConfigField("String", "BUILD_COMMIT", "\"$buildCommit\"")
    buildConfigField("String", "PRODUCT_NAME", "\"$productName\"")

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Release signing. Put your own key in Android/src/keystore.properties (untracked; template in
  // keystore.properties.example) to sign with it. Without that file the release build is signed with
  // the Android debug key so that it can still be built and installed for testing; such an APK
  // must not be distributed as a release.
  val keystoreFile = rootProject.file("keystore.properties")
  val releaseSigning =
    if (keystoreFile.isFile) {
      val keystoreProps = Properties().apply { keystoreFile.inputStream().use { load(it) } }
      signingConfigs.create("release") {
        storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
        storePassword = keystoreProps.getProperty("storePassword")
        keyAlias = keystoreProps.getProperty("keyAlias")
        keyPassword = keystoreProps.getProperty("keyPassword")
      }
    } else {
      logger.warn(
        "keystore.properties not found: the release APK is signed with the Android debug key."
      )
      signingConfigs.getByName("debug")
    }

  buildTypes {
    release {
      // R8 is not enabled: the app relies on reflection (Hilt, Moshi, protobuf, LiteRT-LM JNI) and
      // a minified build has not been verified on a device. proguard-rules.pro is the place for
      // the keep rules when it is turned on.
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = releaseSigning
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  kotlinOptions {
    jvmTarget = "11"
    freeCompilerArgs += "-Xcontext-receivers"
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
}

androidComponents {
  onVariants { variant ->
    variant.sources.assets?.addGeneratedSourceDirectory(
      generateLegalAssets,
      GenerateLegalAssets::outputDir,
    )
  }
}

dependencies {
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.ui)
  implementation(libs.androidx.ui.graphics)
  implementation(libs.androidx.ui.tooling.preview)
  implementation(libs.androidx.material3)
  implementation(libs.androidx.compose.navigation)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.kotlin.reflect)
  implementation(libs.material.icon.extended)
  implementation(libs.androidx.work.runtime)
  implementation(libs.androidx.datastore)
  implementation(libs.com.google.code.gson)
  implementation(libs.androidx.lifecycle.process)
  implementation(libs.androidx.webkit)
  implementation(libs.litertlm)
  implementation(libs.commonmark)
  implementation(libs.richtext)
  implementation(libs.camerax.core)
  implementation(libs.camerax.camera2)
  implementation(libs.camerax.lifecycle)
  implementation(libs.camerax.view)
  implementation(libs.openid.appauth)
  implementation(libs.androidx.splashscreen)
  implementation(libs.protobuf.javalite)
  implementation(libs.hilt.android)
  implementation(libs.hilt.navigation.compose)
  implementation(libs.play.services.oss.licenses)
  implementation(platform(libs.firebase.bom))
  implementation(libs.firebase.analytics)
  implementation(libs.firebase.messaging)
  implementation(libs.androidx.exifinterface)
  implementation(libs.moshi.kotlin)
  kapt(libs.hilt.android.compiler)
  testImplementation(libs.junit)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.ui.test.junit4)
  androidTestImplementation(libs.hilt.android.testing)
  debugImplementation(libs.androidx.ui.tooling)
  debugImplementation(libs.androidx.ui.test.manifest)
  ksp(libs.moshi.kotlin.codegen)
  implementation(libs.mlkit.genai.prompt)
  implementation(libs.mcp.kotlin.sdk)
  implementation(libs.ktor.client.android)
  implementation(libs.ktor.client.core)
}

protobuf {
  protoc { artifact = "com.google.protobuf:protoc:4.26.1" }
  generateProtoTasks { all().forEach { it.plugins { create("java") { option("lite") } } } }
}
