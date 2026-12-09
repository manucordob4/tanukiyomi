package eu.kanade.tachiyomi.ui.webview

import android.app.assist.AssistContent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.net.toUri
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import eu.kanade.tachiyomi.util.view.setComposeContent
import kotlinx.serialization.json.Json
import mihon.core.navigation.LocalAssistUrl
import mihon.core.navigation.WebViewRoute

class WebViewActivity : BaseActivity() {

    private var assistUrl: String? = null

    init {
        registerSecureActivity(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                OVERRIDE_TRANSITION_OPEN,
                R.anim.shared_axis_x_push_enter,
                R.anim.shared_axis_x_push_exit,
            )
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.shared_axis_x_push_enter, R.anim.shared_axis_x_push_exit)
        }
        super.onCreate(savedInstanceState)

        val route = intent.getStringExtra(ROUTE_KEY)?.let { Json.decodeFromString<WebViewRoute>(it) }
            // TNK -->
            ?: legacyRoute()
            // TNK <--
            ?: run {
                finish()
                return
            }

        setComposeContent {
            CompositionLocalProvider(LocalAssistUrl provides { assistUrl = it }) {
                WebViewScreen(route, onNavigateUp = ::finish)
            }
        }
    }

    // TNK -->
    // Extensions still start this activity with the extras it took before the route, e.g. to solve a CAPTCHA
    private fun legacyRoute(): WebViewRoute? {
        val extras = intent.extras ?: return null
        val url = extras.getString(LEGACY_URL_KEY) ?: return null

        @Suppress("DEPRECATION")
        val sourceId = (extras.get(LEGACY_SOURCE_KEY) as? Number)?.toLong()
        return WebViewRoute(url, extras.getString(LEGACY_TITLE_KEY), sourceId)
    }
    // TNK <--

    override fun onProvideAssistContent(outContent: AssistContent) {
        super.onProvideAssistContent(outContent)
        assistUrl?.let { outContent.webUri = it.toUri() }
    }

    override fun finish() {
        super.finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                OVERRIDE_TRANSITION_CLOSE,
                R.anim.shared_axis_x_pop_enter,
                R.anim.shared_axis_x_pop_exit,
            )
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.shared_axis_x_pop_enter, R.anim.shared_axis_x_pop_exit)
        }
    }

    companion object {
        private const val ROUTE_KEY = "route_key"

        // TNK -->
        private const val LEGACY_URL_KEY = "url_key"
        private const val LEGACY_SOURCE_KEY = "source_key"
        private const val LEGACY_TITLE_KEY = "title_key"
        // TNK <--

        fun newIntent(context: Context, url: String, sourceId: Long? = null, title: String? = null): Intent {
            return Intent(context, WebViewActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(ROUTE_KEY, Json.encodeToString(WebViewRoute(url, title, sourceId)))
            }
        }
    }
}
