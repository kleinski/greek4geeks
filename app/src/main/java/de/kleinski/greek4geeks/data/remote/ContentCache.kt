package de.kleinski.greek4geeks.data.remote

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

internal class ContentCache(private val filesDir: File) {
    private val first = File(filesDir, "content_cache")
    private val second = File(filesDir, "content_cache_alternate")
    private val pointer = File(filesDir, "content_cache_active")

    // Existing installations used the first directory without a pointer.
    fun activeDirectory(): File = if (pointer.isFile && pointer.readText() == second.name) second else first

    fun prepareUpdate(): File {
        val target = if (activeDirectory() == first) second else first
        if (!target.deleteRecursively() || !target.mkdir()) {
            throw IOException("Content-Cache konnte nicht vorbereitet werden.")
        }
        return target
    }

    fun activate(directory: File) {
        val pendingPointer = File.createTempFile("content_cache_", ".tmp", filesDir)
        try {
            pendingPointer.writeText(directory.name)
            Files.move(pendingPointer.toPath(), pointer.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            pendingPointer.delete()
        }
    }
}
