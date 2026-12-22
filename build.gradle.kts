import java.io.FileNotFoundException
import java.net.URI

buildscript {
    dependencies {
        classpath(libs.kotlin.gradle)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
}

tasks.wrapper {
    gradleVersion = "latest"
}

tasks.register("update") {
    group = "help"
    description = "Moves Gradle, compileSdk and everything in libs.versions.toml to the newest stable version."
    dependsOn(tasks.wrapper)
    val catalog = file("gradle/libs.versions.toml")

    doLast {
        // Only "no such page" means "not in this repository". Network errors stop the update.
        fun download(url: String): String? =
            try { URI(url).toURL().readText() } catch (_: FileNotFoundException) { null }

        fun newest(url: String, version: Regex): String? =
            download(url)
                ?.let { text -> version.findAll(text).map { it.groupValues[1] } }

                ?.maxWithOrNull { a, b ->
                    val (x, y) = listOf(a, b).map { v -> v.split('.').map(String::toInt) }
                    x.zip(y) { p, q -> p.compareTo(q) }.firstOrNull { it != 0 } ?: x.size.compareTo(y.size)
                }

        val repos = listOf(
            "https://dl.google.com/dl/android/maven2",
            "https://repo1.maven.org/maven2",
            "https://plugins.gradle.org/m2",
        )
        var text = catalog.readText()
        fun set(key: String, version: String) {
            val line = Regex("(?m)^$key = \"(.*)\"$")
            val old = checkNotNull(line.find(text)) { "No version '$key' in $catalog" }.groupValues[1]
            if (old != version) println("$key: $old -> $version")
            text = text.replace(line, "$key = \"$version\"")
        }

        Regex("""(module|id) = "([^"]+)", version\.ref = "([^"]+)"""").findAll(text).toList().forEach {
            val (kind, id, key) = it.destructured
            val path = (if (kind == "id") "$id:$id.gradle.plugin" else id).split(':')
                .let { (group, name) -> "${group.replace('.', '/')}/$name" }
            val version = repos.firstNotNullOfOrNull { repo ->
                newest("$repo/$path/maven-metadata.xml", Regex("""<version>(\d+(?:\.\d+)*)</version>"""))
            }
            set(key, checkNotNull(version) { "No stable version found for $id" })
        }
        val sdk = newest(
            "https://dl.google.com/android/repository/repository2-3.xml",
            Regex("""path="platforms;android-(\d+(?:\.\d+)?)""""),
        )
        set("compileSdk", checkNotNull(sdk) { "Could not read the Android SDK repository" })
        catalog.writeText(text)
    }
}
