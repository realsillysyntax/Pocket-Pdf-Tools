package com.example.notifications

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class TopicSubscriptionState {
  UNKNOWN,
  SUBSCRIBED,
  UNSUBSCRIBED,
}

interface FcmTopicOperator {
  fun subscribe(topic: String, onComplete: (Boolean) -> Unit)

  fun unsubscribe(topic: String, onComplete: (Boolean) -> Unit)

  fun ensureTokenInitialized(onComplete: (Boolean) -> Unit) {
    onComplete(true)
  }
}

class FirebaseFcmTopicOperator(context: Context) : FcmTopicOperator {
  private val appContext = context.applicationContext

  private fun ensureMessagingInstance(): FirebaseMessaging? =
    runCatching {
      if (FirebaseApp.getApps(appContext).isEmpty()) {
        FirebaseApp.initializeApp(appContext)
      }
      FirebaseMessaging.getInstance()
    }.getOrNull()

  override fun ensureTokenInitialized(onComplete: (Boolean) -> Unit) {
    val messaging = ensureMessagingInstance()
    if (messaging == null) {
      onComplete(false)
      return
    }
    runCatching {
      messaging.token.addOnCompleteListener { task ->
        // Never log or expose the raw registration token.
        val hasToken = task.isSuccessful && !task.result.isNullOrBlank()
        onComplete(hasToken)
      }
    }.onFailure {
      onComplete(false)
    }
  }

  override fun subscribe(topic: String, onComplete: (Boolean) -> Unit) {
    val messaging = ensureMessagingInstance()
    if (messaging == null) {
      onComplete(false)
      return
    }
    runCatching {
      messaging.subscribeToTopic(topic).addOnCompleteListener { task ->
        onComplete(task.isSuccessful)
      }
    }.onFailure {
      onComplete(false)
    }
  }

  override fun unsubscribe(topic: String, onComplete: (Boolean) -> Unit) {
    val messaging = ensureMessagingInstance()
    if (messaging == null) {
      onComplete(false)
      return
    }
    runCatching {
      messaging.unsubscribeFromTopic(topic).addOnCompleteListener { task ->
        onComplete(task.isSuccessful)
      }
    }.onFailure {
      onComplete(false)
    }
  }
}

/**
 * Synchronizes subscription to the single public Pocket PDF announcement topic
 * ([ANNOUNCEMENT_TOPIC]) with the user's announcement notification preference.
 *
 * Topic membership is intentionally decoupled from Android OS notification permission: denying or
 * revoking `POST_NOTIFICATIONS` must not silently unsubscribe the user from their topic preference
 * (incoming foreground/data messages still archive into the In-App Notification Center).
 *
 * Works strictly on the Firebase Spark (free) plan with zero server keys or token exposure.
 */
class FcmTopicManager(
  context: Context,
  private val preferencesStore: NotificationPreferencesStore,
  private val topicOperator: FcmTopicOperator = FirebaseFcmTopicOperator(context),
) {
  private val appContext = context.applicationContext
  private val prefs: SharedPreferences =
    appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _subscriptionState = MutableStateFlow(readState())
  val subscriptionState: StateFlow<TopicSubscriptionState> = _subscriptionState.asStateFlow()

  private fun readState(): TopicSubscriptionState {
    val raw = prefs.getString(KEY_TOPIC_SUBSCRIPTION_STATE, TopicSubscriptionState.UNKNOWN.name)
    return TopicSubscriptionState.entries.firstOrNull { it.name == raw }
      ?: TopicSubscriptionState.UNKNOWN
  }

  private fun persistState(state: TopicSubscriptionState) {
    prefs.edit().putString(KEY_TOPIC_SUBSCRIPTION_STATE, state.name).apply()
    _subscriptionState.value = state
  }

  fun isEligibleForAnnouncements(
    updatesEnabled: Boolean = preferencesStore.state.value.appUpdatesEnabled,
  ): Boolean = updatesEnabled

  /**
   * Synchronizes subscription state for [ANNOUNCEMENT_TOPIC] based strictly on user preference:
   * - Subscribes when app update announcements are enabled.
   * - Unsubscribes only when the user turns off app update announcements.
   * - Never unsubscribes merely because OS notification permission is denied.
   */
  fun syncSubscription(
    updatesEnabled: Boolean = preferencesStore.state.value.appUpdatesEnabled,
    forceSync: Boolean = false,
  ) {
    val eligible = isEligibleForAnnouncements(updatesEnabled)
    val current = _subscriptionState.value

    if (eligible) {
      topicOperator.ensureTokenInitialized { _ -> }
      if (current != TopicSubscriptionState.SUBSCRIBED || forceSync) {
        topicOperator.subscribe(ANNOUNCEMENT_TOPIC) { success ->
          if (success) {
            persistState(TopicSubscriptionState.SUBSCRIBED)
          }
        }
      }
    } else {
      if (current == TopicSubscriptionState.SUBSCRIBED || forceSync) {
        topicOperator.unsubscribe(ANNOUNCEMENT_TOPIC) { success ->
          if (success) {
            persistState(TopicSubscriptionState.UNSUBSCRIBED)
          }
        }
      } else if (current == TopicSubscriptionState.UNKNOWN) {
        persistState(TopicSubscriptionState.UNSUBSCRIBED)
      }
    }
  }

  /**
   * Called from [PocketPdfFirebaseMessagingService.onNewToken]. Never stores or logs the token.
   */
  fun onNewTokenReceived(hasValidToken: Boolean) {
    if (!hasValidToken) return
    val eligible = isEligibleForAnnouncements()
    val current = _subscriptionState.value
    if (eligible || current == TopicSubscriptionState.SUBSCRIBED) {
      syncSubscription(forceSync = true)
    } else {
      persistState(TopicSubscriptionState.UNSUBSCRIBED)
    }
  }

  fun resetForTests() {
    prefs.edit().clear().commit()
    _subscriptionState.value = TopicSubscriptionState.UNKNOWN
  }

  companion object {
    const val ANNOUNCEMENT_TOPIC = "pocket_pdf_updates"
    const val PREFS_NAME = "pocket_pdf_fcm_prefs"
    private const val KEY_TOPIC_SUBSCRIPTION_STATE = "fcm_topic_updates_state"
  }
}
