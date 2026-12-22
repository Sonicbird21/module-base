package dev.module

import android.content.pm.ApplicationInfo
import android.util.StringBuilderPrinter
import dev.module.core.Logger
import dev.module.core.PatchContext
import dev.module.patches.patches
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam

/** Entry point: installs every patch once the target app's classes are ready. */
class Main : XposedModule() {
    override fun onPackageReady(param: PackageReadyParam) {
        // Other packages can load into the same process later (WebView, for example).
        if (!param.isFirstPackage) return

        Logger.attach(this)
        val appVersion = versionCode(param.applicationInfo)
        Logger.info("Module ${BuildConfig.VERSION_NAME} in ${param.packageName} (version code $appVersion)")
        val context = PatchContext(this, param)
        PatchContext.current = context
        patches.forEach { patch ->
            // One broken patch must not stop the others.
            runCatching { patch.install(context) }
                .onSuccess { Logger.info("Installed: ${patch.name}") }
                .onFailure { Logger.error("Failed: ${patch.name}", it) }
        }
    }

    /** No Context exists this early, and `dump` is the only public API that shows the version without one. */
    private fun versionCode(app: ApplicationInfo): String = runCatching {
        val dump = StringBuilder().also { app.dump(StringBuilderPrinter(it), "") }
        Regex("""versionCode=(\d+)""").find(dump)?.groupValues?.get(1)
    }.getOrNull() ?: "unknown"
}
