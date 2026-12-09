package mihon.core.firebase

import android.content.Context

/**
 * SY-specific file
 */
object FirebaseConfig {
    // TNK -->
    val isConfigured: Boolean = false

    fun log(message: String) = Unit

    fun setUserProperty(name: String, value: String) = Unit
    // TNK <--

    fun init(context: Context) = Unit

    fun setAnalyticsEnabled(enabled: Boolean) = Unit

    fun setCrashlyticsEnabled(enabled: Boolean) = Unit

    fun recordException(throwable: Throwable) = Unit
}
