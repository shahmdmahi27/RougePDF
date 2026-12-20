package com.shahmdmahi.rougepdf.data

import android.util.Log
import com.shahmdmahi.rougepdf.BuildConfig

/** Structured logger wrapper that strips file names and sensitive details in release builds. */
object RougeLogger {
    private const val TAG = "RougePDF"

    fun debug(event: String, detail: String = "") {
        if (BuildConfig.DEBUG) {
            val suffix = if (detail.isBlank()) "" else " | $detail"
            Log.d(TAG, "$event$suffix")
        }
    }

    fun warn(event: String) {
        Log.w(TAG, event)
    }

    fun error(event: String, throwable: Throwable? = null) {
        if (BuildConfig.DEBUG && throwable != null) {
            Log.e(TAG, event, throwable)
        } else {
            Log.e(TAG, event)
        }
    }
}
