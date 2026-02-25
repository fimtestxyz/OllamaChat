package com.ollamachat.data.repository

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class WebViewSearchClient @Inject constructor(
    @ApplicationContext private val context: Context
) {
    /**
     * Loads a URL in a headless WebView (with JS enabled) and returns
     * the fully-rendered outerHTML once result nodes appear in the DOM.
     */
    suspend fun fetchRenderedHtml(url: String, timeoutMs: Long = 12_000L): String? {
        return withTimeoutOrNull(timeoutMs) {
            withContext(Dispatchers.Main) {   // WebView MUST live on Main thread
                suspendCancellableCoroutine { cont ->
                    val webView = buildWebView(context)

                    webView.addJavascriptInterface(
                        HtmlBridge {
                            if (cont.isActive) {
                                cont.resume(it)
                                webView.post { webView.destroy() }
                            }
                        },
                        "HtmlBridge"
                    )

                    webView.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String) {
                            // Poll until Google result cards appear (up to ~6 s)
                            view.evaluateJavascript(
                                """
                                (function poll(n) {
                                    var hits = document.querySelectorAll(
                                        'div.g, div.yuRUbf, div.tF2Cxc, div[data-hveid] a[href]'
                                    );
                                    if (hits.length > 0 || n <= 0) {
                                        window.HtmlBridge.onHtml(
                                            document.documentElement.outerHTML
                                        );
                                    } else {
                                        setTimeout(function(){ poll(n - 1); }, 300);
                                    }
                                })(20);
                                """.trimIndent(),
                                null
                            )
                        }
                    }

                    cont.invokeOnCancellation { webView.post { webView.destroy() } }
                    webView.loadUrl(url)
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun buildWebView(context: Context) = WebView(context).apply {
        settings.apply {
            javaScriptEnabled        = true
            domStorageEnabled        = true
            blockNetworkImage        = true   // skip images → faster load
            loadsImagesAutomatically = false
            // Spoof a real desktop Chrome so Google serves full search results
            userAgentString =
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/124.0.0.0 Safari/537.36"
        }
    }

    private class HtmlBridge(private val callback: (String) -> Unit) {
        @JavascriptInterface
        fun onHtml(html: String) = callback(html)
    }
}