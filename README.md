# VGI – Vegetable Growing Intelligence

Offline Android app for planning and managing vegetable growing in many environments: outdoor farms, greenhouses, balconies, rooftops, indoor gardens, vertical farms, hydroponics, aeroponics, container gardens and research facilities.

The full specification is in [docs/SRS.md](docs/SRS.md). What is built so far is listed in [docs/STATUS.md](docs/STATUS.md).

## Rules this project follows

- Java only. There are no Kotlin source files and no Kotlin DSL.
- UI is XML layouts with Material Components. Jetpack Compose is not used.
- Gradle scripts use Groovy.
- Data is stored in a local SQLite database through `SQLiteOpenHelper`.
- The app never asks for the `INTERNET` permission, and Android cloud backup is turned off.

## Build

Toolchain, pinned to what is in the local Gradle cache so the build works offline:

| Item | Version |
|---|---|
| Android Gradle Plugin | 7.2.2 |
| Gradle (wrapper) | 7.4.2 |
| JDK | 11 (Android Studio's bundled `jre`) |
| compileSdk / targetSdk | 32 |
| minSdk | 24 (Android 7.0) |

```bash
# Git Bash
export JAVA_HOME="/c/Program Files/Android/Android Studio/jre"
./gradlew --offline testDebugUnitTest assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

In Android Studio, open the folder and set the Gradle JDK to the embedded JDK (11).

## Layout

```
app/src/main/java/com/vgi/
  MainActivity.java          bottom navigation host
  core/ServiceLocator.java   manual dependency injection
  core/database/             schema, migrations, seeding, backup/restore
  core/utilities/            units, numbers, dates
  data/dao/                  SQL access
  data/repository/           background-thread repository
  domain/models/             plain Java models
  domain/usecases/           calculation engines (no Android imports)
  feature/<screen>/          Fragment + ViewModel per screen
app/src/main/assets/vegetable_data/species.tsv   starter crop dataset (30 species)
app/src/test/                JVM unit tests for the engines
```

## About the crop data

The values in `species.tsv` are typical reference ranges taken from general horticultural sources. Examples are temperature limits, spacing, days to maturity, FAO-56 crop coefficients and yields. They have not been reviewed by an agronomist. Check them before anyone relies on the yield or harvest numbers.
