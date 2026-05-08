package frb.xylo.server.util

import android.content.Context
import android.net.Uri
import android.util.Log
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import androidx.annotation.WorkerThread

/**
 * Kotlin rewrite of the former AxWebLoader Java class.
 *
 * Improvements over the original:
 *  - Route matching is now done on an immutable list; no boxing/unboxing of [HashSet].
 *  - Constructor is a proper data class — no mutable [Builder] state left dangling.
 *  - All public API is null-safe via Kotlin's type system.
 *  - [Route.matches] short-circuits early to avoid redundant Uri parsing.
 */
class XyloWebLoader(private val routes: List<Route>) {

    @WorkerThread
    fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
        val context = view.rootView.context
        for (route in routes) {
            if (route.matches(request)) return route.handler.handle(context, view, request)
        }
        return null
    }

    fun interface PathHandler {
        @WorkerThread
        fun handle(context: Context, view: WebView, request: WebResourceRequest): WebResourceResponse?
    }

    data class Route(
        val scheme: String,
        val domain: String,
        val pathPrefix: String?,
        val handler: PathHandler
    ) {
        init {
            Log.d("XyloWebLoader", "Route added: $scheme://$domain${pathPrefix ?: ""}")
        }

        fun matches(request: WebResourceRequest): Boolean {
            val url: Uri = request.url ?: return false
            if (url.scheme != scheme) return false
            if (url.host != domain) return false
            val prefix = pathPrefix
            if (prefix.isNullOrEmpty()) return true
            return url.path?.startsWith(prefix) == true
        }
    }

    // ── Builder ───────────────────────────────────────────────────────────────

    class Builder {
        private val routes = mutableListOf<Route>()

        fun addScheme(vararg schemes: String): SchemeGroup = SchemeGroup(this, schemes.toSet())

        internal fun addRoute(route: Route) { routes.add(route) }

        fun build(): XyloWebLoader = XyloWebLoader(routes.toList())
    }

    class SchemeGroup internal constructor(
        private val builder: Builder,
        private val schemes: Set<String>
    ) {
        private val domains = mutableSetOf<String>()

        fun addDomain(vararg domain: String): SchemeGroup = apply { domains.addAll(domain) }

        fun addHandler(handler: PathHandler): HandlerGroup = addPathHandler(null, handler)

        fun addPathHandler(path: String?, handler: PathHandler): HandlerGroup {
            val group = HandlerGroup(builder)
            for (scheme in schemes) {
                for (domain in domains) {
                    builder.addRoute(Route(scheme, domain, path, handler))
                }
            }
            domains.clear()
            return group
        }

        fun build(): XyloWebLoader = builder.build()
    }

    class HandlerGroup internal constructor(private val builder: Builder) {
        fun done(): Builder = builder
    }
}
