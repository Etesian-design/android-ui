extensions.configure<com.android.build.api.dsl.LibraryExtension> {
    // The apps' shrinkers must keep the names the looks find the libraries' widgets by.
    defaultConfig { consumerProguardFiles("consumer-rules.pro") }
}
dependencies {
    testImplementation(rootProject.libs.junit)
}
