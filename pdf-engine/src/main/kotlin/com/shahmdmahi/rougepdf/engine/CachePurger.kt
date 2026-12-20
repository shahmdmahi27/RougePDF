package com.shahmdmahi.rougepdf.engine

import java.io.File

/** Purges temporary scratch and share directories safely without touching user files. */
object CachePurger {
    const val SCRATCH_DIR_NAME: String = "pdf_scratch"
    const val SHARE_DIR_NAME: String = "share"

    fun scratchDir(cacheDir: File): File = File(cacheDir, SCRATCH_DIR_NAME).apply { mkdirs() }

    fun shareDir(cacheDir: File): File = File(cacheDir, SHARE_DIR_NAME).apply { mkdirs() }

    fun purge(cacheDir: File) {
        deleteChildren(File(cacheDir, SCRATCH_DIR_NAME))
        deleteChildren(File(cacheDir, SHARE_DIR_NAME))
    }

    fun managedBytes(cacheDir: File): Long = directorySize(File(cacheDir, SCRATCH_DIR_NAME)) + directorySize(File(cacheDir, SHARE_DIR_NAME))

    private fun deleteChildren(dir: File) {
        if (!dir.exists()) return
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                child.deleteRecursively()
            } else {
                child.delete()
            }
        }
    }

    private fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
