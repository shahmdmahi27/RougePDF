package com.shahmdmahi.rougepdf.engine

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

/** Writes output to a temporary sibling file and atomically replaces the target on success. */
object AtomicFileOutput {

    fun write(target: File, block: (File) -> Unit): File {
        val parent = ensureParentDir(target)
        val temp = File.createTempFile("rouge_tmp_", ".part", parent)
        val failure = runCatching {
            block(temp)
            check(temp.exists() && temp.length() > 0L) { "Generated output file is empty." }
            check(!target.exists() || target.delete()) { "Could not replace existing target file." }
            if (!temp.renameTo(target)) {
                copyWithSync(temp, target)
                temp.delete()
            }
        }.exceptionOrNull()
        if (failure != null) {
            temp.delete()
            throw if (failure is IOException) failure else IOException(failure.message, failure)
        }
        return target
    }

    private fun ensureParentDir(target: File): File {
        val parent = target.parentFile ?: throw IOException("Target has no parent directory: ${target.path}")
        if (!parent.exists() && !parent.mkdirs()) {
            throw IOException("Could not create parent directory: ${parent.path}")
        }
        return parent
    }

    private fun copyWithSync(source: File, dest: File) {
        FileInputStream(source).use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output)
                output.fd.sync()
            }
        }
    }
}
