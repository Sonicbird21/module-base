# Vector module base

Template for Android modules on [Vector](https://github.com/JingMatrix/Vector) with Kotlin, the modern
libxposed API and [DexKit](https://github.com/LuckyPray/DexKit).

## New module

1. Clone this project.
2. Edit the `module.*` lines at the top of `gradle.properties`: app id, name, version and the apps to hook.
   Nothing in the source needs renaming.
3. Build and install, then enable the module in Vector:

   ```
   ./gradlew installDebug
   adb shell am force-stop com.example.target
   ```

You need JDK 21 or newer and the Android SDK (`ANDROID_HOME`). Missing SDK parts are downloaded by the build.
Release APK: `./gradlew assembleRelease`, then look in `app/build/outputs/apk/release/`.

## New patch

Create a file in `app/src/main/kotlin/dev/module/patches/`:

```kotlin
package dev.module.patches

import dev.module.core.Patch
import dev.module.core.methodFingerprint

private val shouldShowAds by methodFingerprint {
    returnType = "boolean"
    paramCount = 0
    usingStrings("ads_enabled")
}

val hideAds = Patch("Hide ads") {
    shouldShowAds.hook { false }
}
```

Then add `hideAds` to the list in `Patches.kt`. If a patch fails, the log says which one and the others still run.

Inside a patch you have:

| | |
|---|---|
| `method.hook { chain -> }` | Replaces a method. `chain.proceed()` runs the original, `chain.args` are its arguments. |
| `classLoader`, `packageName` | Of the hooked app. |
| `module` | The full libxposed API. |

## Fingerprints

App updates rename obfuscated classes, methods and fields. A fingerprint describes what the code *does*, and DexKit
finds it at runtime, whatever it is called in this version.

| One match | Several matches |
|---|---|
| `classFingerprint { }` gives a `Class<*>` | `classesFingerprint { }` |
| `methodFingerprint { }` gives a `Method` | `methodsFingerprint { }` |
| `constructorFingerprint { }` gives a `Constructor<*>` | `constructorsFingerprint { }` |
| `fieldFingerprint { }` gives a `Field` | `fieldsFingerprint { }` |

The left ones need exactly one match, the right ones at least one. Otherwise the patch fails and the log names the
fingerprint and lists what matched, so a wrong method is never hooked.

Use one fingerprint inside another to narrow things down:

```kotlin
private val adConfig by classFingerprint { usingStrings("ads_enabled", "ads_interval") }

private val isPremium by methodFingerprint {
    declaredClass(adConfig)              // is in that class
    returnType = "boolean"
}
private val premiumField by fieldFingerprint {
    addReadMethod(isPremium.descriptor)  // is read by that method
}
private val showBanner by methodFingerprint {
    addInvoke(isPremium.descriptor)      // calls that method
}
```

Some code has nothing special to search for, but something next to it does. Start there and follow it with `classFrom`,
`methodFrom`, `constructorFrom` or `fieldFrom`. `.data` is what DexKit knows about a fingerprint: `invokes`, `callers`,
`usingFields`, `methods`, `superClass` and so on.

```kotlin
private val adCounter by fieldFrom { isPremium.data.usingFields.single { it.field.typeName == "int" }.field }
private val adLoader by methodFrom { showBanner.data.invokes.single { it.paramCount == 3 } }
```

Prefer `single { }` to a position such as `invokes[2]`: positions shift easily with an update.
Inside these, `dexkit` is all of DexKit, for example to search only certain packages:

```kotlin
private val player by classFrom {
    dexkit.findClass {
        searchPackages("com.example.player")
        matcher { usingStrings("buffering") }
    }.single()
}
```

Rules that survive updates: texts (`usingStrings`), numbers (`usingNumbers`), types from Android or Java, number of
parameters, and links to other fingerprints. Do not use obfuscated names such as `a.b.c`: they change with every
version. `usingStrings` also matches parts of a text, `usingEqStrings` only the whole text. All rules are in the
[DexKit documentation](https://luckypray.org/DexKit/en/).

Read fingerprints in the patch itself, not first inside a `hook { }`. Then a broken one shows up when the app starts.

## Logging

`Logger` works in every file, not only in patches:

```kotlin
Logger.debug("Details while developing")
Logger.info("Something happened")
Logger.warn("Unexpected, but fine")
Logger.error("Something broke", exception) // the exception is optional and adds the stack trace
```

Messages show up in Vector's log and in `adb logcat -s <module.id>`.

## Search cache

DexKit results are cached until the app or the module is updated, so only the first start searches.

## Newest versions

```
./gradlew update
```

This moves Gradle, the Android Gradle plugin, Kotlin, libxposed, DexKit, `compileSdk` and every library you add to
`gradle/libs.versions.toml` to the newest stable version. On GitHub you can do the same with
Actions > Build > Run workflow, which commits the new versions only if the build passes. If an update breaks your build, restore the `gradle` folder with git.
