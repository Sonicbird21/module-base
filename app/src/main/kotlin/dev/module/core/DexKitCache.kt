package dev.module.core

import org.luckypray.dexkit.DexKitCacheBridge
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.Properties

class DexKitCache(private val file: File, private val stamp: String) : DexKitCacheBridge.Cache {
    private val entries = Properties()

    init {
        entries.setProperty(STAMP, stamp)
        load()
    }

    override fun getString(key: String, default: String?): String? = entries.getProperty(key, default)

    override fun putString(key: String, value: String) = change { setProperty(key, value) }

    override fun getStringList(key: String, default: List<String>?): List<String>? =
        entries.getProperty(key)?.let { if (it.isEmpty()) emptyList() else it.split('\n') } ?: default

    override fun putStringList(key: String, value: List<String>) = putString(key, value.joinToString("\n"))

    override fun remove(key: String) = change { remove(key) }

    override fun getAllKeys(): Collection<String> = entries.stringPropertyNames() - STAMP

    override fun clearAll() = change { keys.retainAll(setOf(STAMP)) }

    /** Adds what is on disk, unless it belongs to another version of the app or the module. */
    private fun load() {
        val saved = Properties()
        try {
            file.inputStream().use(saved::load)
        } catch (_: FileNotFoundException) {
            return // Nothing saved yet.
        } catch (e: Exception) {
            Logger.warn("Cannot read the search cache $file, searching again", e)
            return
        }
        if (saved.getProperty(STAMP) == stamp) entries.putAll(saved)
    }

    /** The app's processes share the file: lock it and load what the others saved before writing. */
    @Synchronized
    private fun change(block: Properties.() -> Unit) {
        try {
            file.parentFile?.mkdirs()
            RandomAccessFile("$file.lock", "rw").use { lock ->
                lock.channel.lock()
                load()
                entries.block()
                save()
            }
        } catch (e: IOException) {
            entries.block() // Still use the result until the app closes.
            Logger.warn("Cannot save the search cache $file, the next start searches again", e)
        }
    }

    private fun save() {
        val temp = File.createTempFile(file.name, null, file.parentFile)
        try {
            temp.outputStream().use { entries.store(it, null) }
            Files.move(temp.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            temp.delete()
        }
    }

    private companion object {
        const val STAMP = "stamp"
    }
}
