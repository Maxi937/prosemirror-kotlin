import java.io.FileInputStream
import java.net.URL
import java.util.Properties
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication

plugins {
  alias(libs.plugins.kotlinMultiplatform).apply(false)
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ktlint)
  alias(libs.plugins.dokka)
}

repositories {
  mavenCentral()
}

dependencies {
  implementation(libs.kotlin.stdlib)
}

val versionProperties = Properties()
versionProperties.load(FileInputStream("$projectDir/version.properties"))

// GitHub Packages rejects re-publishing an existing version, so CI passes -PpublishVersion=<base>-<sha>
// to give every build a unique version. Locally this falls back to version.properties.
val publishVersion = providers.gradleProperty("publishVersion")
  .getOrElse(versionProperties["projectVersion"] as String)

// GitHub Packages exposes a Maven endpoint per repository, so the owner/repo below select which
// repository hosts the artifacts. Override them in ~/.gradle/gradle.properties (github.owner /
// github.repo) or the GITHUB_OWNER / GITHUB_REPO environment variables to publish from a fork.
val githubOwner = providers.gradleProperty("github.owner")
  .orElse(providers.environmentVariable("GITHUB_OWNER"))
  .getOrElse("Maxi937")
val githubRepo = providers.gradleProperty("github.repo")
  .orElse(providers.environmentVariable("GITHUB_REPO"))
  .getOrElse("prosemirror-kotlin")

// Every module publishes under a single group, so consumers depend on
// io.github.maxi937.prosemirror:<module> and Gradle picks the target variant from the module metadata.
allprojects {
  group = "io.github.maxi937.prosemirror"
  version = publishVersion
}

subprojects {
  apply(plugin = "maven-publish")
  apply(plugin = "org.jetbrains.dokka") // TODO: use alias

  val srcUrl = "https://github.com/$githubOwner/$githubRepo/tree/main/${project.name}/"
  afterEvaluate { // afterEvaluate so that project.ext values will be available
    project.tasks.dokkaHtml {
      dokkaSourceSets {
        val commonMain by getting {
          sourceLink {
            // Unix based directory relative path to the root of the project (where you execute gradle respectively).
            localDirectory.set(file("src/commonMain/kotlin"))

            // URL showing where the source code can be accessed through the web browser
            remoteUrl.set(URL("${srcUrl}src/main/src/commonMain/kotlin"))

            // Suffix which is used to append the line number to the URL. Use #L for GitHub
            remoteLineSuffix.set("#lines-")
          }
        }

        val jvmMain by getting {
          sourceLink {
            // Unix based directory relative path to the root of the project (where you execute gradle respectively).
            localDirectory.set(file("src/jvmMain/kotlin"))

            // URL showing where the source code can be accessed through the web browser
            remoteUrl.set(URL("${srcUrl}src/main/src/jvmMain/kotlin"))

            // Suffix which is used to append the line number to the URL. Use #L for GitHub
            remoteLineSuffix.set("#lines-")
          }
        }

        val nativeMain by getting {
          sourceLink {
            // Unix based directory relative path to the root of the project (where you execute gradle respectively).
            localDirectory.set(file("src/nativeMain/kotlin"))

            // URL showing where the source code can be accessed through the web browser
            remoteUrl.set(URL("${srcUrl}src/main/src/nativeMain/kotlin"))

            // Suffix which is used to append the line number to the URL. Use #L for GitHub
            remoteLineSuffix.set("#lines-")
          }
        }
      }
    }

    configure<PublishingExtension> {
      publications.withType<MavenPublication> {
        pom {
          name.set(project.name)
          description.set(project.ext.get("pomDescription") as String)
          url.set(srcUrl)

          scm {
            connection.set("git@github.com:$githubOwner/$githubRepo.git")
            url.set("https://github.com/$githubOwner/$githubRepo.git")
          }
          licenses {
            license {
              name.set("Apache License 2.0")
              url.set("https://www.apache.org/licenses/LICENSE-2.0")
              distribution.set("repo")
            }
          }
        }
      }

      repositories {
        maven {
          name = "GitHubPackages"
          url = uri("https://maven.pkg.github.com/$githubOwner/$githubRepo")
          credentials {
            // CI injects GITHUB_ACTOR + GITHUB_TOKEN; locally set github.username / github.token in
            // ~/.gradle/gradle.properties. GitHub Packages requires auth even to read public packages.
            username = (project.findProperty("github.username") as String?)
              ?: System.getenv("GITHUB_ACTOR")
            password = (project.findProperty("github.token") as String?)
              ?: System.getenv("GITHUB_TOKEN")
          }
        }
      }
    }
  }
}

val javaVersion = JavaVersion.VERSION_17

tasks.withType<JavaCompile> {
  options.encoding = "UTF-8"
  sourceCompatibility = javaVersion.toString()
  targetCompatibility = javaVersion.toString()
}
