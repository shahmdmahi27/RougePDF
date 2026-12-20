package com.shahmdmahi.rougepdf.engine

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import kotlin.math.roundToInt

/**
 * Thread-safe wrapper over Android [PdfRenderer] with a memory-class-aware LRU bitmap cache.
 */
class PdfPageRenderer(
    context: Context,
    private val file: File,
) : Closeable {
    private val mutex = Mutex()
    private val pfd: ParcelFileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer: PdfRenderer = PdfRenderer(pfd)
    private val cache: LruCache<String, Bitmap>

    val pageCount: Int
        get() = renderer.pageCount

    init {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memoryClassMb = am?.memoryClass ?: 128
        val budgetKb = ((memoryClassMb * 1024) / 12).coerceIn(8 * 1024, 32 * 1024)
        cache = object : LruCache<String, Bitmap>(budgetKb) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
        }
    }

    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        if (pageIndex !in 0 until pageCount) return@withContext null
        val clampedWidth = targetWidthPx.coerceIn(64, 2400)
        val key = "$pageIndex@$clampedWidth"
        cache.get(key)?.let { cached ->
            if (!cached.isRecycled) return@withContext cached
        }
        mutex.withLock {
            cache.get(key)?.let { cached ->
                if (!cached.isRecycled) return@withLock cached
            }
            renderer.openPage(pageIndex).use { page ->
                val aspect = page.height.toFloat() / page.width.coerceAtLeast(1)
                val targetHeight = (clampedWidth * aspect).roundToInt().coerceIn(64, 3200)
                val bitmap = Bitmap.createBitmap(clampedWidth, targetHeight, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                cache.put(key, bitmap)
                bitmap
            }
        }
    }

    fun cacheSizeKb(): Int = cache.size()

    fun cacheMaxSizeKb(): Int = cache.maxSize()

    fun evictAll() {
        cache.evictAll()
    }

    override fun close() {
        cache.evictAll()
        runCatching { renderer.close() }
        runCatching { pfd.close() }
    }
}
