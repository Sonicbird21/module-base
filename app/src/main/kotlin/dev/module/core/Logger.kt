package dev.module.core

import android.util.Log
import io.github.libxposed.api.XposedModule

object Logger {
    private lateinit var module: XposedModule
    private val tag by lazy { module.moduleApplicationInfo.packageName }

    fun attach(module: XposedModule) {
        this.module = module
    }

    fun debug(message: String, error: Throwable? = null) = write(Log.DEBUG, message, error)
    fun info(message: String, error: Throwable? = null) = write(Log.INFO, message, error)
    fun warn(message: String, error: Throwable? = null) = write(Log.WARN, message, error)
    fun error(message: String, error: Throwable? = null) = write(Log.ERROR, message, error)

    private fun write(level: Int, message: String, error: Throwable?) {
        Log.println(level, tag, if (error == null) message else "$message\n${Log.getStackTraceString(error)}")
        module.log(level, null, message, error)
    }
}