/*
 * Copyright 2026 pyamsoft
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at:
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import com.android.build.api.dsl.LibraryExtension
import com.deezer.caupain.plugin.DependenciesUpdateTask
import com.deezer.caupain.policies.StabilityLevelPolicy
import dev.detekt.gradle.extensions.FailOnSeverity
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
  // Android AGP
  // https://developer.android.com/studio/build#top-level
  alias(libs.plugins.android) apply false

  // Fix Android build cache
  // https://github.com/gradle/android-cache-fix-gradle-plugin
  alias(libs.plugins.android.cacheFix) apply true

  // Kotlin Android Plugin
  // Ensure we always match with the latest Kotlin build
  // Even though this is apply: false, it places the latest Kotlin on the
  // classpath. Without this line, the kotlin-stdlib will be whatever is shipped
  // with AGP, which can then lead to odd build errors in applications:
  //
  // ===
  // e: Class 'com.pyamsoft.cachify.Cached' was compiled by a pre-release version of
  // Kotlin and cannot be loaded by this version of the compiler.
  // ===
  //
  alias(libs.plugins.kotlin.android) apply false

  // Dokka
  // https://github.com/Kotlin/dokka
  alias(libs.plugins.dokka) apply true

  // Spotless
  // https://github.com/diffplug/spotless
  alias(libs.plugins.spotless) apply true

  // Caupain
  // https://github.com/deezer/caupain/blob/main/gradle-plugin/README.md
  alias(libs.plugins.caupain) apply true

  // Detekt
  // https://detekt.dev/docs/gettingstarted/gradle
  alias(libs.plugins.detekt) apply true
}

subprojects {
  apply(plugin = rootProject.libs.plugins.android.asProvider().get().pluginId)
  apply(plugin = "maven-publish")

  extensions.configure<LibraryExtension> {
    compileSdk = rootProject.libs.versions.compileSdk.get().toInt()
    compileSdkMinor = rootProject.libs.versions.compileSdkMinor.get().toInt()

    defaultConfig {
      minSdk = rootProject.libs.versions.minSdk.get().toInt()

      // Consumer proguard file
      consumerProguardFiles("proguard-rules.pro")
    }

    compileOptions {
      sourceCompatibility = JavaVersion.VERSION_21
      targetCompatibility = JavaVersion.VERSION_21

      // Flag to enable support for the new language APIs
      isCoreLibraryDesugaringEnabled = true
    }

    publishing {
      singleVariant("release") {
        withSourcesJar()
        withJavadocJar()
      }
    }

    buildTypes {
      debug {
        isMinifyEnabled = false
        isShrinkResources = false
      }

      release {
        isMinifyEnabled = false
        isShrinkResources = false
      }
    }

    buildFeatures {
      buildConfig = false
    }
  }

  extensions.configure<KotlinAndroidProjectExtension> {
    compilerOptions {
      languageVersion = KotlinVersion.KOTLIN_2_5
      jvmTarget = JvmTarget.JVM_21
      freeCompilerArgs.add("-Xexplicit-api=strict")
    }
  }

  afterEvaluate {
    extensions.configure<PublishingExtension> {
      publications {
        create<MavenPublication>("Cachify") {
          from(project.components["release"])

          artifactId = project.name
          groupId = "com.github.pyamsoft.cachify"
          version = "0.3.18"
        }
      }
    }
  }

  dependencies {
    add("coreLibraryDesugaring", rootProject.libs.android.desugar)
  }
}

detekt {
  debug = true
  buildUponDefaultConfig = true
  parallel = true
  failOnSeverity = FailOnSeverity.Warning
  config.setFrom(projectDir.absolutePath + "/tools/detekt/config.yml")
}

spotless {
  java {
    target(
        fileTree(projectDir) {
          include("**/*.java")
          exclude("**/build/**", ".git/**", ".gradle/**", "node_modules/**")
        },
    )

    removeUnusedImports()
    trimTrailingWhitespace()
    endWithNewline()
    leadingTabsToSpaces(2)
  }
  kotlin {
    target(
        fileTree(projectDir) {
          include("**/*.kt")
          exclude("**/build/**", ".git/**", ".gradle/**", "node_modules/**")
        },
    )
    ktfmt(libs.versions.ktfmt.get())

    trimTrailingWhitespace()
    endWithNewline()
    leadingTabsToSpaces(2)
  }
  kotlinGradle {
    target("*.gradle.kts")
    ktfmt(libs.versions.ktfmt.get())

    trimTrailingWhitespace()
    endWithNewline()
    leadingTabsToSpaces(2)
  }
}

caupain {
  repositories {
    libraries {
      repository(DefaultRepositories.google)
      repository(DefaultRepositories.mavenCentral)
      repository(DefaultRepositories.gradlePlugins)
    }
    plugins {
      repository(DefaultRepositories.gradlePlugins)
      repository(DefaultRepositories.google)
      repository(DefaultRepositories.mavenCentral)
    }
  }
}

// Caupain Version Strategy
tasks.withType<DependenciesUpdateTask>().configureEach {
  // Pick only "stable" versions
  selectIf(StabilityLevelPolicy)
}
