import com.android.build.api.dsl.LibraryExtension

plugins {
    alias(libs.plugins.android.library) apply false
}

// Every module is an Android library built from its folder's src/ (and res/), as its Android.bp builds it for the ROM,
// and published as com.bompotis.etesian:ui-<module>. The version is the release's (-PuiVersion=1.2.3).
val uiVersion = (findProperty("uiVersion") as String?) ?: "0.0.0-local"
subprojects {
    apply(plugin = "com.android.library")
    apply(plugin = "maven-publish")
    group = "com.bompotis.etesian"
    version = uiVersion
    extensions.configure<LibraryExtension> {
        namespace = "com.bompotis.etesian.${project.name}"
        compileSdk { version = release(37) }
        defaultConfig { minSdk = 31 }
        compileOptions {
            sourceCompatibility = JavaVersion.VERSION_11
            targetCompatibility = JavaVersion.VERSION_11
        }
        sourceSets.getByName("main") {
            java.srcDir("src")
            kotlin.srcDir("src")
            if (file("res").exists()) res.srcDir("res")
            if (file("AndroidManifest.xml").exists()) manifest.srcFile("AndroidManifest.xml")
        }
        sourceSets.getByName("test") {
            java.srcDir("test")
            kotlin.srcDir("test")
        }
        testOptions { unitTests.isReturnDefaultValues = true }
        publishing { singleVariant("release") { withSourcesJar() } }
    }
    afterEvaluate {
        extensions.configure<PublishingExtension> {
            publications.create<MavenPublication>("release") {
                from(components["release"])
                artifactId = "ui-${project.name}"
                pom {
                    name.set("Etesian UI: ${project.name}")
                    url.set("https://github.com/Etesian-design/android-ui")
                    licenses { license { name.set("AGPL-3.0-only"); url.set("https://www.gnu.org/licenses/agpl-3.0.txt") } }
                }
            }
            repositories {
                maven {
                    name = "GitHubPackages"
                    url = uri("https://maven.pkg.github.com/Etesian-design/android-ui")
                    credentials {
                        username = System.getenv("GITHUB_ACTOR") ?: "etesian"
                        password = System.getenv("GITHUB_TOKEN") ?: System.getenv("GITHUB_PACKAGES_TOKEN")
                    }
                }
            }
        }
    }
}
