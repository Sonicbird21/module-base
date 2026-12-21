package dev.module.core

import org.luckypray.dexkit.DexKitCacheBridge
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.Properties

class DexKitCache(private val file: File, stamp: String) : DexKitCacheBridge.Cache {
    private val entries = Properties()

    init {
        try {
            file.inputStream().use(entries::load)
        } catch (_: Exception) {
            
        }
        if (entries.getProperty(STAMP) != stamp) entries.clear()
        entries.setProperty(STAMP, stamp)
    }

    override fun getString(key: String, default: String?): String? = entries.getProperty(key, default)

    override fun putString(key: String, value: String) = change { setProperty(key, value) }

    override fun getStringList(key: String, default: List<String>?): List<String>? =
        entries.getProperty(key)?.let { if (it.isEmpty()) emptyList() else it.split('\n') } ?: default

    override fun putStringList(key: String, value: List<String>) = putString(key, value.joinToString("\n"))

    override fun remove(key: String) = change { remove(key) }

    override fun getAllKeys(): Collection<String> = entries.stringPropertyNames() - STAMP

    override fun clearAll() = change { keys.retainAll(setOf(STAMP)) }

    @Synchronized
    private fun change(block: Properties.() -> Unit) {
        entries.block()
        
        try {
            file.parentFile?.mkdirs()
            val temp = File.createTempFile(file.name, null, file.parentFile)
            try {
                temp.outputStream().use { entries.store(it, null) }
                Files.move(temp.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            } finally {
                temp.delete()
            }
        } catch (_: IOException) {
            
        }
    }

    private companion object {
        const val STAMP = "stamp"
    }
}
