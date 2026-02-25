package com.ollamachat.data.repository

import com.vladsch.flexmark.html2md.converter.FlexmarkHtmlConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import javax.inject.Inject
import javax.inject.Singleton

data class SearchEntry(
    val url: String,
    val title: String,
    val snippet: String?
)

@Singleton
class SearchRepository @Inject constructor(
    private val httpClient: OkHttpClient,
    private val webViewClient: WebViewSearchClient      // ← NEW
) {
    private val converter by lazy { FlexmarkHtmlConverter.builder().build() }

    suspend fun searchGoogle(query: String, limit: Int = 5): List<SearchEntry> {
        val encodedQuery = query.trim().replace(" ", "+")
        val searchUrl = "https://www.google.com/search?q=$encodedQuery&num=${limit * 2}&hl=en"

        val html = webViewClient.fetchRenderedHtml(searchUrl)
            ?: throw RuntimeException("WebView timed out loading search results")

        if (html.contains("detected unusual traffic") ||
            html.contains("g-recaptcha") ||
            html.contains("please type the characters")
        ) {
            throw RuntimeException("Google CAPTCHA triggered — try again later")
        }

        return parseResults(html, limit)
    }

    private fun parseResults(html: String, limit: Int): List<SearchEntry> {
        val doc = Jsoup.parse(html)

        // Cast a wide net — Google changes class names frequently
        val candidates = doc.select("div.g, div.yuRUbf, div.tF2Cxc, div[data-hveid]")

        val seen    = mutableSetOf<String>()
        val results = mutableListOf<SearchEntry>()

        for (element in candidates) {
            if (results.size >= limit) break

            val anchor = element.selectFirst("a[href]") ?: continue
            var url    = anchor.attr("href")

            // Skip internal Google links
            if (url.isBlank() ||
                url.startsWith("/search") ||
                url.startsWith("#") ||
                url.startsWith("https://www.google")
            ) continue

            // Unwrap /url?q=https://...&... redirect if present
            if (url.contains("/url?")) {
                url = url.substringAfter("q=").substringBefore("&")
            }

            if (!url.startsWith("http") || !seen.add(url)) continue

            val title   = element.selectFirst("h3")?.text()
                            ?: anchor.text().take(120).ifBlank { url }

            val snippet = element.selectFirst(
                "div.VwiC3b, div.IsZvec, span.st, div[data-sncf]"
            )?.text()

            results += SearchEntry(url = url, title = title, snippet = snippet)
        }

        return results
    }

    suspend fun convertUrlToMarkdown(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
            )
            .build()
        httpClient.newCall(request).execute().use { response ->
            val html = response.body?.string().orEmpty()
            if (html.isBlank()) throw RuntimeException("Empty response from $url")
            val document = Jsoup.parse(html)
            sanitizeDocument(document)
            val bodyHtml = document.body()?.html() ?: html
            converter.convert(bodyHtml)
                ?: throw RuntimeException("Markdown conversion failed for $url")
        }
    }

    private fun sanitizeDocument(doc: org.jsoup.nodes.Document) {
        doc.select("script,style,meta,noscript,link,header,footer,nav,aside").remove()
    }
}