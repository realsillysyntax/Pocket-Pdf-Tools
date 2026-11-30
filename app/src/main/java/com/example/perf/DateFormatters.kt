package com.example.perf

import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Thread-local cached date formatters that eliminate per-item / per-recomposition
 * SimpleDateFormat allocations in scrolling LazyColumn/LazyGrid lists.
 */
object PocketDateFormatters {
  private val shortCardFormatter =
    object : ThreadLocal<Pair<Locale, SimpleDateFormat>>() {
      override fun initialValue(): Pair<Locale, SimpleDateFormat> {
        val locale = Locale.getDefault()
        return locale to SimpleDateFormat("MMM d, HH:mm", locale)
      }
    }

  private val txTimestampFormatter =
    object : ThreadLocal<Pair<Locale, SimpleDateFormat>>() {
      override fun initialValue(): Pair<Locale, SimpleDateFormat> {
        val locale = Locale.getDefault()
        return locale to SimpleDateFormat("MMM d, HH:mm:ss", locale)
      }
    }

  private val fileStampFormatter =
    object : ThreadLocal<SimpleDateFormat>() {
      override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
    }

  private val localizedShortDateTimeFormatter =
    object : ThreadLocal<Pair<Locale, DateFormat>>() {
      override fun initialValue(): Pair<Locale, DateFormat> {
        val locale = Locale.getDefault()
        return locale to DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, locale)
      }
    }

  fun formatShortCardDate(epochMs: Long): String {
    val currentLocale = Locale.getDefault()
    val pair = shortCardFormatter.get()
    val sdf =
      if (pair != null && pair.first == currentLocale) {
        pair.second
      } else {
        SimpleDateFormat("MMM d, HH:mm", currentLocale).also {
          shortCardFormatter.set(currentLocale to it)
        }
      }
    return sdf.format(Date(epochMs))
  }

  fun formatTransactionDate(epochMs: Long): String {
    val currentLocale = Locale.getDefault()
    val pair = txTimestampFormatter.get()
    val sdf =
      if (pair != null && pair.first == currentLocale) {
        pair.second
      } else {
        SimpleDateFormat("MMM d, HH:mm:ss", currentLocale).also {
          txTimestampFormatter.set(currentLocale to it)
        }
      }
    return sdf.format(Date(epochMs))
  }

  fun formatLocalizedDateTime(epochMs: Long): String {
    val currentLocale = Locale.getDefault()
    val pair = localizedShortDateTimeFormatter.get()
    val fmt =
      if (pair != null && pair.first == currentLocale) {
        pair.second
      } else {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, currentLocale).also {
          localizedShortDateTimeFormatter.set(currentLocale to it)
        }
      }
    return fmt.format(Date(epochMs))
  }

  fun formatFileStamp(epochMs: Long = System.currentTimeMillis()): String {
    val sdf = fileStampFormatter.get() ?: SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
    return sdf.format(Date(epochMs))
  }
}
