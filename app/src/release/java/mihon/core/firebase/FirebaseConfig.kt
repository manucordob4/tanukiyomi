package mihon.core.firebase

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics

/**
 * SY-specific file
 */
object FirebaseConfig {
    private var analytics: FirebaseAnalytics? = null
    private var crashlytics: FirebaseCrashlytics? = null

    // TNK -->
    var isConfigured: Boolean = false
        private set

    fun init(context: Context) {
        if (FirebaseApp.initializeApp(context) == null) return
        analytics = FirebaseAnalytics.getInstance(context)
        crashlytics = FirebaseCrashlytics.getInstance()
        isConfigured = true
    }

    fun log(message: String) {
        crashlytics?.log(message)
    }

    fun setUserProperty(name: String, value: String) {
        analytics?.setUserProperty(name, value)
    }
    // TNK <--

    fun setAnalyticsEnabled(enabled: Boolean) {
        analytics?.setAnalyticsCollectionEnabled(enabled)
    }

    fun setCrashlyticsEnabled(enabled: Boolean) {
        crashlytics?.isCrashlyticsCollectionEnabled = enabled
    }

    fun recordException(throwable: Throwable) {
        crashlytics?.recordException(throwable)
    }
}
