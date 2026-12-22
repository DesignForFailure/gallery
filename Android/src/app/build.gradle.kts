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
// Modified by DesignForFailure, 2026: Compose UI test setup for unit tests, branding properties, legal assets task, release signing, unused dependencies removed, third-party notices task, dirty build commit, deep-link scheme.

import java.util.Properties
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedArtifactResult
import org.gradle.maven.MavenModule
import org.gradle.maven.MavenPomArtifact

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

// The link scheme of this app's deep links: the application id, which is the owner's and not
// Google's. A scheme may contain only letters, digits, "+", "-" and ".".
val productDeepLinkScheme: String = productApplicationId.lowercase().replace('_', '-')

// The license names that a POM file declares (empty when it declares none).
fun readPomLicenseNames(pom: File): List<String> {
  val factory = DocumentBuilderFactory.newInstance()
  factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
  val doc = factory.newDocumentBuilder().parse(pom)
  val licenses = doc.getElementsByTagName("license")
  return (0 until licenses.length).mapNotNull { i ->
    val node = licenses.item(i)
    (0 until node.childNodes.length)
      .map { node.childNodes.item(it) }
      .firstOrNull { it.nodeName == "name" }
      ?.textContent
      ?.trim()
  }
}

// The parent a POM declares as "group:artifact:version", or null.
fun readPomParent(pom: File): String? {
  val factory = DocumentBuilderFactory.newInstance()
  factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
  val parent = factory.newDocumentBuilder().parse(pom).documentElement.childNodes.let { nodes ->
    (0 until nodes.length).map { nodes.item(it) }.firstOrNull { it.nodeName == "parent" }
  } ?: return null
  fun child(name: String) =
    (0 until parent.childNodes.length)
      .map { parent.childNodes.item(it) }
      .firstOrNull { it.nodeName == name }
      ?.textContent
      ?.trim()
  val group = child("groupId")
  val artifact = child("artifactId")
  val version = child("version")
  return if (group != null && artifact != null && version != null) "$group:$artifact:$version" else null
}

// Runs a git command in the checkout and returns its output, or null when git is unavailable, the
// build is not in a git checkout or the command fails.
fun gitOutput(vararg args: String): String? =
  try {
    val process =
      ProcessBuilder("git", *args).directory(rootDir).redirectErrorStream(true).start()
    val out = process.inputStream.bufferedReader().readText().trim()
    if (process.waitFor() == 0) out else null
  } catch (e: Exception) {
    null
  }

// The commit this build was made from, shown in the licenses screen so that the source offer can be
// matched to the app. "unknown" when the build does not run in a git checkout. A "-dirty" suffix
// means that the working tree had uncommitted changes (tracked files edited or untracked files
// added, for example branding.properties): the commit alone is then not the source of this APK.
val buildCommit: String =
  gitOutput("rev-parse", "HEAD")?.takeIf { it.matches(Regex("[0-9a-f]{40}")) }?.let { commit ->
    // Untracked files count, ignored ones (build output, keystore.properties) do not.
    val dirty = gitOutput("status", "--porcelain")?.isNotEmpty() ?: true
    if (dirty) "$commit-dirty" else commit
  } ?: "unknown"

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

// Copyright notices and license texts of the MIT, BSD, CC0 and similar components. The OSS licenses
// plugin only links to those licenses; they require the copyright notice and the permission text to
// travel with the app. The texts are the components' own license files kept in
// third_party_notices/ (manifest.txt says which dependency each one belongs to). This task reads the
// dependencies that the variant really packages, writes the matching texts to
// assets/legal/THIRD_PARTY_NOTICES.txt, copies the notice files that a dependency carries itself
// (the LiteRT-LM native libraries), and fails the build when
//  - a text is missing, empty or has no copyright line,
//  - a dependency's own notice file is not in the dependency, or
//  - a packaged dependency whose POM names an MIT, BSD, CC0 or similar license has no entry.
abstract class GenerateThirdPartyNotices : DefaultTask() {
  /** third_party_notices/ with manifest.txt and the text files. */
  @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val noticesDir: DirectoryProperty

  /** "group:artifact:version=absolute path of the file" for every packaged dependency. */
  @get:Input abstract val packaged: ListProperty<String>

  /** The dependency files (also an input so that a changed dependency reruns the task). */
  @get:InputFiles @get:PathSensitive(PathSensitivity.NONE) abstract val packagedFiles: ConfigurableFileCollection

  /** "group:artifact:version|license name;license name" read from the dependencies' POM files. */
  @get:Input abstract val pomLicenses: ListProperty<String>

  @get:OutputDirectory abstract val outputDir: DirectoryProperty

  private class Entry(val pattern: String, val textFile: String?, val artifactEntry: String?, val extra: String?)

  /** Manifest pattern for data that the app's own code carries (not a dependency): always applies. */
  private val APP_ENTRY = "(this app)"

  private fun matches(pattern: String, ga: String): Boolean =
    if (pattern.endsWith("*")) ga.startsWith(pattern.dropLast(1)) else ga == pattern

  @TaskAction
  fun generate() {
    val dir = noticesDir.get().asFile
    val problems = mutableListOf<String>()

    val entries =
      dir.resolve("manifest.txt").readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.map { line ->
        val parts = line.split("|").map { it.trim() }
        if (parts.size < 2 || parts[0].isEmpty() || parts[1].isEmpty()) {
          throw GradleException("third_party_notices/manifest.txt: cannot read the line '$line'")
        }
        if (parts[1].startsWith("@")) {
          if (parts.size < 3 || parts[2].isEmpty()) {
            throw GradleException("third_party_notices/manifest.txt: '$line' needs an asset name as third column")
          }
          Entry(parts[0], null, parts[1].drop(1), parts[2])
        } else {
          Entry(parts[0], parts[1], null, parts.getOrNull(2))
        }
      }

    // group:artifact:version -> file
    val deps = packaged.get().associate { it.substringBefore("=") to File(it.substringAfter("=")) }
    fun ga(coord: String) = coord.substringBeforeLast(":")

    val legal = outputDir.get().asFile.resolve("legal")
    legal.deleteRecursively()
    legal.mkdirs()

    // Entries that match nothing are only reported: a dependency may have been removed.
    for (e in entries) {
      if (e.pattern != APP_ENTRY && deps.keys.none { matches(e.pattern, ga(it)) }) {
        logger.warn("third_party_notices/manifest.txt: '${e.pattern}' matches no packaged dependency")
      }
    }

    val body = StringBuilder()
    val covered = mutableSetOf<String>()
    for (e in entries) {
      val hits = if (e.pattern == APP_ENTRY) listOf("this app") else deps.keys.filter { matches(e.pattern, ga(it)) }.sorted()
      if (hits.isEmpty()) continue
      covered += hits.map { ga(it) }
      if (e.textFile != null) {
        val text = dir.resolve(e.textFile)
        if (!text.isFile || text.readText().isBlank()) {
          problems += "${hits.joinToString()}: the notice text third_party_notices/${e.textFile} is missing or empty"
          continue
        }
        val content = text.readText().trim()
        if (!Regex("copyright", RegexOption.IGNORE_CASE).containsMatchIn(content)) {
          problems += "third_party_notices/${e.textFile} has no copyright line"
          continue
        }
        body.append("=".repeat(78)).append('\n')
        body.append("Applies to: ").append(hits.joinToString(", ")).append('\n')
        e.extra?.let { body.append("Covers: ").append(it).append('\n') }
        body.append("=".repeat(78)).append("\n\n").append(content).append("\n\n\n")
      } else {
        val file = deps.getValue(hits.first())
        val found = ZipFile(file).use { zip ->
          val zipEntry = zip.getEntry(e.artifactEntry)
          zipEntry?.let { zip.getInputStream(it).readBytes() }
        }
        if (found == null || found.isEmpty()) {
          problems += "${hits.first()} does not carry the notice file '${e.artifactEntry}'"
          continue
        }
        legal.resolve(e.extra!!).writeBytes(found)
      }
    }

    // A packaged dependency with an MIT, BSD, CC0 or similar license in its POM needs an entry.
    val needsNotice =
      Regex("mit|bsd|isc|cc0|creative commons|public domain|zlib|mozilla|mpl|eclipse|epl|cddl|unlicense", RegexOption.IGNORE_CASE)
    for (line in pomLicenses.get()) {
      val coord = line.substringBefore("|")
      val names = line.substringAfter("|")
      if (needsNotice.containsMatchIn(names) && ga(coord) !in covered) {
        problems += "$coord is licensed '$names' in its POM and has no entry in third_party_notices/manifest.txt"
      }
      if (names.startsWith("no license declared")) {
        logger.warn("Third-party notices: $coord: $names; its notice was not checked.")
      }
    }

    if (problems.isNotEmpty()) {
      throw GradleException(
        "Third-party notices are incomplete:\n  " + problems.joinToString("\n  ") +
          "\nAdd or fix the text under third_party_notices/ and list it in manifest.txt."
      )
    }

    val header =
      "Third-party notices\n" +
        "===================\n\n" +
        "This app includes the components below. Each is under the license whose copyright\n" +
        "notice and permission text follow. The notices of the components under the Apache\n" +
        "License 2.0 are in the Apache-2.0 text and the generated list of third-party libraries;\n" +
        "the notices of the LiteRT-LM native libraries are in their own document.\n" +
        "This file is generated by the build from the dependencies that this build packages.\n\n\n"
    legal.resolve("THIRD_PARTY_NOTICES.txt").writeText(header + body.toString())
  }
}

val repoRoot = rootDir.resolve("../..").canonicalFile
val generateLegalAssets by
  tasks.registering(GenerateLegalAssets::class) {
    legalFiles.from(repoRoot.resolve("NOTICE"), repoRoot.resolve("SOURCE_OFFER.txt"))
    legalFiles.from(fileTree(repoRoot.resolve("LICENSES")) { include("*.txt") })
  }

android {
  testOptions { unitTests { isIncludeAndroidResources = true } }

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
    buildConfigField("String", "DEEP_LINK_SCHEME", "\"$productDeepLinkScheme\"")
    manifestPlaceholders["deepLinkScheme"] = productDeepLinkScheme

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

    // The notices of the MIT/BSD/CC0 components, from the dependencies this variant packages.
    val packagedArtifacts = variant.runtimeConfiguration.incoming.artifacts
    val moduleDependencies = dependencies
    val thirdPartyNotices =
      tasks.register<GenerateThirdPartyNotices>(
        "generate${variant.name.replaceFirstChar { it.uppercase() }}ThirdPartyNotices"
      ) {
        noticesDir.set(repoRoot.resolve("third_party_notices"))
        packagedFiles.from(packagedArtifacts.artifactFiles)
        packaged.set(
          packagedArtifacts.resolvedArtifacts.map { artifacts ->
            artifacts.mapNotNull { artifact ->
              (artifact.id.componentIdentifier as? ModuleComponentIdentifier)?.let {
                "${it.group}:${it.module}:${it.version}=${artifact.file.absolutePath}"
              }
            }
          }
        )
        // Evaluated when the task runs, not while the build is configured. A license that a POM
        // does not declare itself is looked up in its parent POMs (up to five levels); when no
        // license is found, or a parent cannot be read, the line says so.
        pomLicenses.set(
          packagedArtifacts.resolvedArtifacts.map { artifacts ->
            val ids =
              artifacts.mapNotNull { it.id.componentIdentifier as? ModuleComponentIdentifier }.distinct()
            fun pomOf(group: String, module: String, version: String): File? =
              moduleDependencies
                .createArtifactResolutionQuery()
                .forModule(group, module, version)
                .withArtifacts(MavenModule::class.java, MavenPomArtifact::class.java)
                .execute()
                .resolvedComponents
                .flatMap { it.getArtifacts(MavenPomArtifact::class.java) }
                .filterIsInstance<ResolvedArtifactResult>()
                .firstOrNull()
                ?.file
            ids.map { id ->
              var pom = pomOf(id.group, id.module, id.version)
              var names = pom?.let { readPomLicenseNames(it) }.orEmpty()
              var note = ""
              var depth = 0
              while (pom != null && names.isEmpty() && depth < 5) {
                val parent = readPomParent(pom)?.split(":") ?: break
                pom = pomOf(parent[0], parent[1], parent[2])
                if (pom == null) {
                  note = "no license declared; parent POM ${parent.joinToString(":")} could not be read"
                  break
                }
                names = readPomLicenseNames(pom)
                depth++
              }
              if (names.isEmpty() && note.isEmpty()) note = "no license declared in its POM or its parents"
              "${id.group}:${id.module}:${id.version}|" + names.joinToString("; ").ifEmpty { note }
            }
          }
        )
        outputDir.set(layout.buildDirectory.dir("generated/thirdPartyNotices/${variant.name}"))
      }
    variant.sources.assets?.addGeneratedSourceDirectory(
      thirdPartyNotices,
      GenerateThirdPartyNotices::outputDir,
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
  // Runs android.icu (the Unicode data of the minimum SDK) in unit tests; test only, not packaged.
  testImplementation(libs.robolectric)
  // Compose UI tests of the deep-link approval dialog run as unit tests under Robolectric.
  testImplementation(platform(libs.androidx.compose.bom))
  testImplementation(libs.androidx.ui.test.junit4)
  testImplementation(libs.androidx.ui.test.manifest)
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
