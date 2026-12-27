package com.example.engagement

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.google.android.play.core.review.ReviewManagerFactory

sealed interface ReviewLaunchOutcome {
  data object FlowCompleted : ReviewLaunchOutcome

  data class ApiUnavailable(val reason: String) : ReviewLaunchOutcome
}

interface InAppReviewGateway {
  fun launchInAppReview(activity: Activity, onComplete: (ReviewLaunchOutcome) -> Unit)
}

class AndroidPlayInAppReviewGateway : InAppReviewGateway {
  override fun launchInAppReview(activity: Activity, onComplete: (ReviewLaunchOutcome) -> Unit) {
    runCatching {
      val manager = ReviewManagerFactory.create(activity.applicationContext)
      manager.requestReviewFlow()
        .addOnSuccessListener { reviewInfo ->
          if (activity.isFinishing || activity.isDestroyed) {
            onComplete(ReviewLaunchOutcome.FlowCompleted)
            return@addOnSuccessListener
          }
          manager.launchReviewFlow(activity, reviewInfo)
            .addOnCompleteListener {
              // Play In-App Review API intentionally does not disclose whether the user submitted
              // a review or skipped it; always continue normal app flow cleanly.
              onComplete(ReviewLaunchOutcome.FlowCompleted)
            }
        }
        .addOnFailureListener { error ->
          val reason = error.localizedMessage ?: "Play In-App Review unavailable."
          Log.w(TAG, "requestReviewFlow failed: $reason")
          onComplete(ReviewLaunchOutcome.ApiUnavailable(reason))
        }
    }.onFailure { err ->
      val reason = err.localizedMessage ?: "Could not initialize Play In-App Review."
      Log.w(TAG, "Play In-App Review invocation failed: $reason")
      onComplete(ReviewLaunchOutcome.ApiUnavailable(reason))
    }
  }

  companion object {
    private const val TAG = "PlayInAppReview"
  }
}

object PlayStoreListingHelper {
  fun buildMarketIntent(context: Context): Intent =
    Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${context.packageName}")).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

  fun buildWebListingIntent(context: Context): Intent =
    Intent(
      Intent.ACTION_VIEW,
      Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}"),
    ).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

  fun openPlayStoreListing(context: Context): Boolean {
    val marketIntent = buildMarketIntent(context)
    val launchedMarket =
      runCatching {
        if (marketIntent.resolveActivity(context.packageManager) != null) {
          context.startActivity(marketIntent)
          true
        } else {
          false
        }
      }.getOrDefault(false)
    if (launchedMarket) return true

    val webIntent = buildWebListingIntent(context)
    return runCatching {
      if (webIntent.resolveActivity(context.packageManager) != null) {
        context.startActivity(webIntent)
        true
      } else {
        false
      }
    }.getOrDefault(false)
  }
}
