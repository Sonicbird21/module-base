package dev.module.core

import io.github.libxposed.api.XposedInterface.HookHandle
import io.github.libxposed.api.XposedInterface.Hooker
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam
import org.luckypray.dexkit.DexKitCacheBridge
import java.io.File
import java.lang.reflect.Executable

class Patch(val name: String, val install: PatchContext.() -> Unit)

class PatchContext(val module: XposedModule, param: PackageReadyParam) {
    val packageName: String = param.packageName
    val classLoader: ClassLoader = param.classLoader

    val dexkit: DexKitCacheBridge.RecyclableBridge by lazy {
        System.loadLibrary("dexkit")
        val apks = listOf(param.applicationInfo.sourceDir, module.moduleApplicationInfo.sourceDir)
        DexKitCacheBridge.init(
            DexKitCache(
                file = File(param.applicationInfo.dataDir, "cache/${module.moduleApplicationInfo.packageName}.dexkit"),
                stamp = apks.joinToString("|") { "$it@${File(it).lastModified()}" },
            )
        )
        DexKitCacheBridge.create(packageName, classLoader)
    }

    fun Executable.hook(hooker: Hooker): HookHandle = module.hook(this).intercept(hooker)

    companion object {
        lateinit var current: PatchContext
            internal set
    }
}
