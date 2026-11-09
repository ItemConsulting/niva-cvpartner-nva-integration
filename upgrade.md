# Dependency and runtime upgrade

Planned 4 Nov 2026. **Do this first, then the fixes in `review.md`.**

**Done on 9 Nov 2026** on the branch `upgrade-and-fixes`, not yet committed:

- **Versions:** as planned, on Gradle 9.8.2 and Java 21.
- **Build:** `kotlin-reflect` pinned to the Kotlin version, and the extension bundle moved to `[4.0.0, 5.0.0)`.
- **Lint:** `.editorconfig` restored with the `intellij_idea` ktlint style and `package-name` off, then `ktlintFormat` run.
- **Check:** the 196 citations for the 5 researchers were identical before and after.
- **Snapshot:** the state before the review fixes is saved as `git stash` entry "upgrade snapshot (before review fixes)", so it can still be committed on its own.
- **Not tested:** the extension bundle and Java 21 on the Functions host.

The build is about four years behind and pulls in 16 known Jackson advisories. An upgrade looks low-risk, because a trial in a scratch copy needed build script changes but no source changes.

**Don't deploy after this step alone.** The upgraded app still has the blocking bugs in `review.md`, including the search failure that would delete publications.

## Why upgrade first

- **Nothing to regress:** the app has never been deployed (confirmed by the team on 9 Nov), so the upgrade can't affect live users.
- **Less rework:** the fixes and new tests are written once, on the versions that will ship.
- **Clear comparison:** the upgrade shouldn't change any citation, so any difference points to the upgrade. The fixes will change citations on purpose, so they are easier to compare afterwards.

## Packages

| Package | Current | Latest stable | Action |
|---|---|---|---|
| Jackson (`databind`, `core`, `module-kotlin`, `jsr310`) | 2.13.3 | 2.22.4 | Upgrade: 16 advisories (9 high, 7 moderate) |
| Kotlin (plugin and stdlib) | 1.6.20 | 2.4.21 | Upgrade; requires small build script changes |
| `kotlin-test` | 1.6.21 | 2.4.21 | Use `kotlin("test")` so it follows the Kotlin version |
| `azurefunctions` Gradle plugin | 1.12.1 | 1.18.0 | Upgrade |
| `ktlint` Gradle plugin | 10.3.0 | 14.2.0 | Upgrade; rule changes not yet checked |
| `azure-functions-java-library` | 3.0.0 | 3.3.0 | Upgrade |
| Gradle | 8.10 | 9.8.2 (latest 8.x: 8.14.6) | Upgrade; both built in the trial |
| Fuel (`fuel`, `fuel-jackson`) | 2.3.1 | 2.3.1 | Keep for now; see below |
| `kotlin-logging-jvm` | 2.1.21 | 3.0.5 (moved to `oshai`) | Remove: unused |
| `slf4j-simple` | 1.7.36 | 2.0.20 | Remove: unused |

- **Jackson exposure:** real-world risk is lower than the count suggests. The app has no inbound HTTP, only parses JSON from Flowcase and NVA, and doesn't use the polymorphic typing several advisories target. It is still the most important upgrade.
- **Unused packages:** the code logs with `java.util.logging`, and nothing else on the runtime classpath uses SLF4J.
- **Possibly unused:** nothing in the models is a `java.time` type, so `jackson-datatype-jsr310` may be removable along with its `registerModule` call. It was kept in the trial.
- **Fuel:** there are no known advisories, and 2.3.1 is the newest stable release, but it dates from about December 2020 and 3.0 has been in alpha since 2024. Replacing it isn't urgent and shouldn't be mixed into this work, but it is the main long-term maintenance risk.
- **Version mismatch:** `jackson-module-kotlin` brings in `kotlin-reflect` 1.5.30 today and 2.1.21 after the upgrade. Pin it to the Kotlin version.

## Azure runtime settings

- **Extension bundle:** `host.json` uses `[3.3.0, 4.0.0)`, which Microsoft lists as deprecated. Move to `[4.0.0, 5.0.0)`. This was not changed in the trial, and it can only be properly tested on the Functions host.
- **Java version:** the build sets no Java version for Azure and compiles for Java 8. Microsoft lists Java 8 and 17 as supported until September 2027 and Java 21 until September 2028, so Java 21 is the best target.
- **Runtime version:** use 4.x when the function app is created, since 2.x and 3.x are out of support.

## Steps

1. **Record a baseline before changing anything.** Save the citations from the current code. Until `order=desc` is fixed, the search only works through a local proxy that removes that parameter, or a temporary local patch.
2. **Fix the project basics.** Set the executable bit on `gradlew` and restore `.editorconfig` from the Cristin app, so ktlint stops expecting 4-space indentation.
3. **Upgrade the build.** Update the versions and runtime settings above, and remove the unused packages.
4. **Run the checks.** Compile, run `azureFunctionsPackage`, run ktlint with the newer rules, and compare the citations with the baseline. They should be identical.
5. **Continue with `review.md`.** Commit the upgrade separately so it can be reverted on its own.

## Build changes that worked in the trial

```kotlin
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  kotlin("jvm") version "2.4.21"
  id("org.jlleitschuh.gradle.ktlint") version "14.2.0"
  id("com.microsoft.azure.azurefunctions") version "1.18.0"
  application
}

dependencies {
  implementation("com.github.kittinunf.fuel:fuel:2.3.1")
  implementation("com.github.kittinunf.fuel:fuel-jackson:2.3.1")
  implementation(platform("com.fasterxml.jackson:jackson-bom:2.22.4"))
  implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
  implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310")
  implementation("com.microsoft.azure.functions:azure-functions-java-library:3.3.0")
  testImplementation(kotlin("test"))
}

java {
  sourceCompatibility = JavaVersion.VERSION_17
  targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
  compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

// In azurefunctions { setRuntime(...) }:
//   os("Windows"); javaVersion("17")
```

The trial used Java 17. Change these to 21 for the real upgrade and confirm that the build still passes.

## Trial results

The trial ran in a scratch copy, and nothing was changed in this repo.

- **Stack:** Kotlin 2.4.21, Jackson 2.22.4, the latest plugins and Functions library, compiled for Java 17 and run on JDK 21, with the two unused packages removed.
- **Build:** compile and `azureFunctionsPackage` both passed on Gradle 8.14.6 and 9.8.2. So the Gradle 9 plugin bug noted on the Cristin repo's `nva-api-gen` branch didn't block packaging with plugin 1.18.0. Deployment wasn't tested.
- **Behaviour:** 5 researchers, using the proxy, produced the same 184 publications with identical citations, and no errors.
- **Vulnerabilities:** OSV lists no advisories for the upgraded dependency set.
- **Not covered:** the Flowcase write path, ktlint on the upgraded rules, compiling for Java 21, the new extension bundle, and running on the Azure Functions host.

The package log's "dependencies could not be found" warning also appears with the current build. It only refers to the empty `build/classes/java/main` folder, since the project has no Java sources.

## Sources

- [Azure Functions extension bundles](https://learn.microsoft.com/en-us/azure/azure-functions/extension-bundles)
- [Supported languages in Azure Functions](https://learn.microsoft.com/en-us/azure/azure-functions/supported-languages)
- [Compare Azure Functions runtime versions](https://learn.microsoft.com/en-us/azure/azure-functions/functions-versions)
- [OSV vulnerability database](https://osv.dev)
