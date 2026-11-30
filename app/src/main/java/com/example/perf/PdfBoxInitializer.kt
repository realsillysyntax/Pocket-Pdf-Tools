package com.example.perf

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Thread-safe lazy/background initializer for PDFBox-Android so Application.onCreate()
 * never blocks the UI thread during cold launch while every PDF operation stays guaranteed ready.
 */
object PdfBoxInitializer {
  private val initialized = AtomicBoolean(false)
  private val lock = Any()
  private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  fun prewarmAsync(context: Context) {
    if (initialized.get()) return
    val appContext = context.applicationContext
    initScope.launch {
      ensureInitialized(appContext)
    }
  }

  fun ensureInitialized(context: Context) {
    if (initialized.get()) return
    synchronized(lock) {
      if (!initialized.get()) {
        PDFBoxResourceLoader.init(context.applicationContext)
        initialized.set(true)
      }
    }
  }

  fun isInitialized(): Boolean = initialized.get()
}
