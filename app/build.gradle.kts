plugins {
    alias(libs.plugins.android.application)
}

fun config(key: String): String = providers.gradleProperty("module.$key").orNull?.trim().orEmpty()
    .ifEmpty { error("module.$key is missing in gradle.properties") }

android {
    // Package of the source code, not the app id: it stays the same in every module.
    namespace = "dev.module"
    compileSdk {
        val sdk = libs.versions.compileSdk.get().split('.').map(String::toInt)
        version = release(sdk[0]) { minorApiLevel = sdk.getOrElse(1) { 0 } }
    }

    defaultConfig {
        applicationId = config("id")
        minSdk = 27 // the oldest Android that Vector supports
        targetSdk = libs.versions.compileSdk.get().substringBefore('.').toInt()
        versionCode = config("versionCode").toInt()
        versionName = config("versionName")
        fun text(key: String) = config(key).replace("\\", "\\\\").replace("'", "\\'").replace("\"", "\\\"")
        resValue("string", "module_name", text("name"))
        resValue("string", "module_description", text("description"))
    }

    buildFeatures {
        resValues = true
        buildConfig = true // The module version for the log.
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // shortcut: signed with this PC's debug key, use a real signingConfig before you publish a build.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

kotlin {
    compilerOptions {
        // DexKit marks its result cache as experimental.
        optIn.add("org.luckypray.dexkit.annotations.DexKitExperimentalApi")
    }
}

dependencies {
    compileOnly(libs.libxposed.api)
    implementation(libs.dexkit)
    testImplementation(libs.junit)
}

/** Writes META-INF/xposed/, which tells Vector what to load and which apps to hook. */
abstract class XposedMetadata : DefaultTask() {
    @get:Input
    abstract val contents: MapProperty<String, String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun write() = contents.get().forEach { (name, content) ->
        outputDir.file("META-INF/xposed/$name").get().asFile.apply { parentFile.mkdirs() }.writeText(content)
    }
}

val xposedMetadata = tasks.register<XposedMetadata>("xposedMetadata") {
    contents.put("java_init.list", "dev.module.Main\n")
    contents.put("scope.list", config("targets").split(',').joinToString("") { "${it.trim()}\n" })
    contents.put(
        "module.prop",
        """
        minApiVersion=101
        targetApiVersion=${libs.versions.libxposed.get().substringBefore('.')}
        staticScope=true
        """.trimIndent(),
    )
}

androidComponents.onVariants { variant ->
    variant.sources.resources!!.addGeneratedSourceDirectory(xposedMetadata, XposedMetadata::outputDir)
}
