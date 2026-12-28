# Etesian Android UI

The parts every Etesian app for Android shares, so they look and behave alike: a look inspired by the Nokia N9.

| Library | What it gives an app |
|---|---|
| `ui-toolbar` | The bottom toolbar with its back button, actions and menu |
| `ui-theme` | The Etesian page background |
| `ui-fastscroll` | The alphabet fast scroller for lists (`RecyclerView` and `ListView`) |
| `ui-pages` | Dark full-page forms and rows, as Etesian's settings pages use |
| `ui-controls` | Switches, check boxes, radio buttons, sliders, progress bars, text fields and dialog buttons in the same look, for a whole app at once |
| `ui-widgets` | Home screen widgets: a title with a list or a grid of pictures, and a search line, light or dark as the Etesian background |

They need Android 12 (API 31) or later.

## Using them

The libraries are published to GitHub Packages. GitHub asks for a token (classic, with `read:packages`) even to read
public packages:

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven {
            url = uri("https://maven.pkg.github.com/Etesian-design/android-ui")
            credentials {
                username = "token"
                password = System.getenv("GITHUB_PACKAGES_TOKEN")
            }
        }
    }
}
```

```kotlin
// app/build.gradle.kts
dependencies {
    implementation("com.bompotis.etesian:ui-toolbar:<version>")
    implementation("com.bompotis.etesian:ui-fastscroll:<version>")
}
```

`ui-controls` is set up once, with the app's colour; every window the app opens then has the look:

```kotlin
class MyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        EtesianControls.install(this, 0xFF1885DE.toInt())
    }
}
```

`tools/check-controls.sh` opens pages of such an app and fails when a control on one of them still has Android's own look.

`ui-toolbar` works on any phone: on an Etesian phone the bar takes the place of the system's own, elsewhere it stands above
the phone's navigation bar and the page is given room for it.

## Building

```
./gradlew assembleRelease          # the six .aar files
./gradlew publishToMavenLocal      # into ~/.m2, as version 0.0.0-local
```

Each folder also has an `Android.bp`, so an Android (AOSP, LineageOS) build can use this repository as a source
project: the modules are `etesian-toolbar`, `etesian-theme`, `etesian-fastscroll`, `etesian-pages`,
`etesian-controls` and `etesian-widgets`.

## Contributing

Commits follow [Conventional Commits](https://www.conventionalcommits.org) (`npm install` adds the local check).
`feat` and `fix` commits make a release.

## Licence

AGPL-3.0-only with additional terms: see `LICENSE`, `ADDITIONAL-TERMS.md`, `NOTICE` and `TRADEMARKS.md`.
