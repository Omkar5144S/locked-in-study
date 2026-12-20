package app.omkar.lockedin.nativeui.ui.stem

import android.annotation.SuppressLint
import android.graphics.Color
import android.util.LruCache
import android.webkit.WebView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.util.Collections
import java.util.LinkedHashMap

/**
 * M9: Offline KaTeX WebView renderer backed by bundled `assets/katex/`.
 * Supports inline `$...$` and block `$$...$$` equations with an in-memory HTML LRU cache.
 */
object LatexHtmlCache {
    private val cache = LruCache<String, String>(64)

    fun buildHtml(latex: String, displayMode: Boolean, fgHex: String): String {
        val key = "${if (displayMode) "D" else "I"}|$fgHex|$latex"
        cache.get(key)?.let { return it }
        val escaped = latex
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("\r", "")
            .replace("\n", " ")
        val html = """
            <!doctype html>
            <html>
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width,initial-scale=1">
              <link rel="stylesheet" href="katex.min.css">
              <script src="katex.min.js"></script>
              <style>
                html, body {
                  margin: 0;
                  padding: ${if (displayMode) "6px 8px" else "0 2px"};
                  background: transparent;
                  color: $fgHex;
                  overflow-x: auto;
                  font-size: ${if (displayMode) "15px" else "14px"};
                }
                .katex { color: $fgHex; }
              </style>
            </head>
            <body>
              <div id="eq"></div>
              <script>
                try {
                  katex.render('$escaped', document.getElementById('eq'), {
                    displayMode: ${if (displayMode) "true" else "false"},
                    throwOnError: false,
                    strict: false
                  });
                } catch (e) {
                  document.getElementById('eq').textContent = '$escaped';
                }
              </script>
            </body>
            </html>
        """.trimIndent()
        cache.put(key, html)
        return html
    }
}

/**
 * N5: Tracks and caps concurrent KaTeX WebViews (max 3, LRU recycle/evict) so long
 * AI chat threads never leak tens of MB of Chromium renderer memory.
 */
object LatexWebViewPool {
    const val MAX_CONCURRENT_WEBVIEWS = 3

    private val activeKeys: MutableSet<Int> = Collections.synchronizedSet(LinkedHashSet())
    private val lruKeys = object : LinkedHashMap<Int, Long>(MAX_CONCURRENT_WEBVIEWS, 0.75f, true) {}

    @Synchronized
    fun tryAcquire(slotId: Int): Boolean {
        if (activeKeys.contains(slotId)) {
            lruKeys[slotId] = System.nanoTime()
            return true
        }
        if (activeKeys.size >= MAX_CONCURRENT_WEBVIEWS) {
            return false
        }
        activeKeys.add(slotId)
        lruKeys[slotId] = System.nanoTime()
        return true
    }

    @Synchronized
    fun release(slotId: Int, destroyAction: (() -> Unit)? = null) {
        activeKeys.remove(slotId)
        lruKeys.remove(slotId)
        destroyAction?.invoke()
    }

    @Synchronized
    fun activeCount(): Int = activeKeys.size

    @Synchronized
    fun clearForTest() {
        activeKeys.clear()
        lruKeys.clear()
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LatexBlockView(
    latex: String,
    modifier: Modifier = Modifier,
    displayMode: Boolean = true
) {
    val fgArgb = MaterialTheme.colorScheme.onSurface.toArgb()
    val fgHex = remember(fgArgb) { String.format("#%06X", 0xFFFFFF and fgArgb) }
    val cleanLatex = remember(latex) { latex.trim() }
    val html = remember(cleanLatex, displayMode, fgHex) {
        LatexHtmlCache.buildHtml(cleanLatex, displayMode = displayMode, fgHex = fgHex)
    }
    val slotId = remember { Any().hashCode() }
    var acquiredWebView by remember(slotId) { mutableStateOf(false) }

    DisposableEffect(slotId) {
        acquiredWebView = LatexWebViewPool.tryAcquire(slotId)
        onDispose {
            if (acquiredWebView) {
                LatexWebViewPool.release(slotId)
                acquiredWebView = false
            }
        }
    }

    if (!acquiredWebView) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Text(
                text = cleanLatex,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                style = if (displayMode) {
                    MaterialTheme.typography.bodyMedium
                } else {
                    MaterialTheme.typography.bodySmall
                },
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        return
    }

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (displayMode) 36.dp else 22.dp, max = 160.dp),
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(Color.TRANSPARENT)
                settings.javaScriptEnabled = true
                settings.allowFileAccess = true
                settings.builtInZoomControls = false
                settings.displayZoomControls = false
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = true
                loadDataWithBaseURL(
                    "file:///android_asset/katex/",
                    html,
                    "text/html",
                    "UTF-8",
                    null
                )
                tag = html
            }
        },
        update = { webView ->
            if (webView.tag != html) {
                webView.tag = html
                webView.loadDataWithBaseURL(
                    "file:///android_asset/katex/",
                    html,
                    "text/html",
                    "UTF-8",
                    null
                )
            }
        },
        onRelease = { webView ->
            LatexWebViewPool.release(slotId) {
                runCatching {
                    webView.stopLoading()
                    webView.loadUrl("about:blank")
                    webView.clearHistory()
                    webView.removeAllViews()
                    webView.destroy()
                }
            }
            acquiredWebView = false
        }
    )
}
