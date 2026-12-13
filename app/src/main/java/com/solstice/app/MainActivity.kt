package com.solstice.app

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Process
import android.provider.MediaStore
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.WebViewAssetLoader
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    private val filePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val cb = filePathCallback ?: return@registerForActivityResult
        filePathCallback = null
        if (result.resultCode != Activity.RESULT_OK || result.data == null) {
            cb.onReceiveValue(null)
            return@registerForActivityResult
        }
        val data = result.data!!
        val uris = mutableListOf<Uri>()
        val clip = data.clipData
        if (clip != null) {
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i).uri?.let { uris.add(it) }
            }
        } else {
            data.data?.let { uris.add(it) }
        }
        cb.onReceiveValue(if (uris.isNotEmpty()) uris.toTypedArray() else null)
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.parseColor("#05070B")
        window.navigationBarColor = Color.parseColor("#05070B")
        WindowCompat.setDecorFitsSystemWindows(window, true)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        webView = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#05070B"))
            overScrollMode = WebView.OVER_SCROLL_NEVER
        }
        setContentView(webView)

        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            allowContentAccess = true
            cacheMode = WebSettings.LOAD_DEFAULT
            builtInZoomControls = false
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
        }

        webView.addJavascriptInterface(NativeBridge(this), "NativeBridge")
        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                this@MainActivity.filePathCallback?.onReceiveValue(null)
                this@MainActivity.filePathCallback = filePathCallback
                return try {
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        val types = fileChooserParams?.acceptTypes?.filter { it.isNotBlank() } ?: emptyList()
                        type = if (types.size == 1 && types[0].contains("/")) types[0] else "*/*"
                        if (types.size > 1) {
                            putExtra(Intent.EXTRA_MIME_TYPES, types.toTypedArray())
                        }
                        if (fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE) {
                            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                        }
                    }
                    filePickerLauncher.launch(intent)
                    true
                } catch (_: Exception) {
                    this@MainActivity.filePathCallback = null
                    false
                }
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                val resp = assetLoader.shouldInterceptRequest(request.url)
                if (resp != null && request.url.path?.endsWith(".wasm") == true) {
                    resp.mimeType = "application/wasm"
                } else if (resp != null && request.url.path?.endsWith(".js") == true) {
                    resp.mimeType = "application/javascript"
                } else if (resp != null && request.url.path?.endsWith(".ogg") == true) {
                    resp.mimeType = "audio/ogg"
                } else if (resp != null && request.url.path?.endsWith(".mp3") == true) {
                    resp.mimeType = "audio/mpeg"
                }
                return resp
            }

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val host = request.url.host ?: ""
                return host != "appassets.androidplatform.net"
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                webView.evaluateJavascript("window.__handleAndroidBack && window.__handleAndroidBack()") { result ->
                    if (result != "true") {
                        if (webView.canGoBack()) {
                            webView.goBack()
                        } else {
                            moveTaskToBack(true)
                        }
                    }
                }
            }
        })

        webView.loadUrl("https://appassets.androidplatform.net/assets/index.html")
    }

    override fun onResume() {
        super.onResume()
        if (::webView.isInitialized) {
            webView.post {
                webView.evaluateJavascript("window.__onAndroidResume && window.__onAndroidResume()", null)
            }
        }
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }

    inner class NativeBridge(private val context: Context) {

        @JavascriptInterface
        fun copyText(text: String): Boolean {
            return try {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Solstice", text))
                true
            } catch (_: Exception) {
                false
            }
        }

        @JavascriptInterface
        fun hasUsageAccess(): Boolean {
            return try {
                val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    appOps.unsafeCheckOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS,
                        Process.myUid(),
                        context.packageName
                    )
                } else {
                    @Suppress("DEPRECATION")
                    appOps.checkOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS,
                        Process.myUid(),
                        context.packageName
                    )
                }
                mode == AppOpsManager.MODE_ALLOWED
            } catch (_: Exception) {
                false
            }
        }

        @JavascriptInterface
        fun openUsageAccessSettings() {
            runOnUiThread {
                try {
                    val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    Toast.makeText(
                        context,
                        "Enable 'Command Center' in Usage Access, then press Back",
                        Toast.LENGTH_LONG
                    ).show()
                } catch (_: Exception) {
                    Toast.makeText(context, "Open Settings > Apps > Special app access > Usage access", Toast.LENGTH_LONG).show()
                }
            }
        }

        private fun getAppLabel(pm: PackageManager, pkg: String): String {
            return try {
                val ai = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(ai).toString()
            } catch (_: Exception) {
                pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
            }
        }

        private fun aggregateDayEvents(
            usm: UsageStatsManager,
            startMs: Long,
            endMs: Long
        ): Pair<Map<String, Long>, Map<String, Int>> {
            val durations = HashMap<String, Long>()
            val launches = HashMap<String, Int>()
            val activeStart = HashMap<String, Long>()
            val events = usm.queryEvents(startMs, endMs)
            val ev = UsageEvents.Event()

            while (events.hasNextEvent()) {
                events.getNextEvent(ev)
                val pkg = ev.packageName ?: continue
                val t = ev.eventType
                if (t == UsageEvents.Event.ACTIVITY_RESUMED || t == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                    if (!activeStart.containsKey(pkg)) {
                        activeStart[pkg] = ev.timeStamp
                        launches[pkg] = (launches[pkg] ?: 0) + 1
                    }
                } else if (t == UsageEvents.Event.ACTIVITY_PAUSED || t == UsageEvents.Event.MOVE_TO_BACKGROUND) {
                    val st = activeStart.remove(pkg)
                    if (st != null && ev.timeStamp > st) {
                        val delta = ev.timeStamp - st
                        if (delta < 8 * 60 * 60 * 1000L) {
                            durations[pkg] = (durations[pkg] ?: 0L) + delta
                        }
                    }
                }
            }
            for ((pkg, st) in activeStart) {
                if (endMs > st && (endMs - st) < 4 * 60 * 60 * 1000L) {
                    durations[pkg] = (durations[pkg] ?: 0L) + (endMs - st)
                }
            }
            return Pair(durations, launches)
        }

        @JavascriptInterface
        fun getRealScreenTimeJson(): String {
            val root = JSONObject()
            if (!hasUsageAccess()) {
                root.put("granted", false)
                return root.toString()
            }
            return try {
                val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
                val pm = context.packageManager
                val now = System.currentTimeMillis()
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val startOfToday = cal.timeInMillis

                val (todayDurs, todayLaunches) = aggregateDayEvents(usm, startOfToday, now)
                var totalMs = 0L
                var totalLaunches = 0
                val appList = todayDurs.entries
                    .filter { it.value >= 15_000L && it.key != "android" && !it.key.contains("systemui") }
                    .sortedByDescending { it.value }

                val appsJson = JSONArray()
                for ((pkg, ms) in appList) {
                    totalMs += ms
                    val lCount = todayLaunches[pkg] ?: 1
                    totalLaunches += lCount
                    if (appsJson.length() < 20) {
                        val obj = JSONObject()
                        obj.put("pkg", pkg)
                        obj.put("name", getAppLabel(pm, pkg))
                        obj.put("minutes", Math.round(ms / 60000.0))
                        obj.put("seconds", Math.round(ms / 1000.0))
                        obj.put("launches", lCount)
                        appsJson.put(obj)
                    }
                }

                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val dailyMap = JSONObject()
                dailyMap.put(sdf.format(cal.time), Math.round(totalMs / 60000.0))
                for (i in 1..6) {
                    val dEnd = cal.timeInMillis
                    cal.add(Calendar.DAY_OF_YEAR, -1)
                    val dStart = cal.timeInMillis
                    val (durs, _) = aggregateDayEvents(usm, dStart, dEnd)
                    var dTotal = 0L
                    for ((pkg, ms) in durs) {
                        if (ms >= 15_000L && pkg != "android" && !pkg.contains("systemui")) {
                            dTotal += ms
                        }
                    }
                    dailyMap.put(sdf.format(cal.time), Math.round(dTotal / 60000.0))
                }

                root.put("granted", true)
                root.put("totalMinutes", Math.round(totalMs / 60000.0))
                root.put("appsUsedCount", appList.size)
                root.put("totalLaunches", totalLaunches)
                root.put("apps", appsJson)
                root.put("daily", dailyMap)
                root.put("updatedAt", now)
                root.toString()
            } catch (e: Exception) {
                root.put("granted", false)
                root.put("error", e.message ?: "Error reading usage stats")
                root.toString()
            }
        }

        @JavascriptInterface
        fun saveBackupToDownloads(filename: String, content: String): Boolean {
            return try {
                val safeName = filename.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val mime = if (safeName.endsWith(".csv")) "text/csv" else "application/json"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                        put(MediaStore.Downloads.MIME_TYPE, mime)
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    }
                    val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    if (uri != null) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(content.toByteArray(Charsets.UTF_8))
                        }
                        runOnUiThread {
                            Toast.makeText(context, "Saved to Downloads/$safeName", Toast.LENGTH_SHORT).show()
                        }
                        return true
                    }
                    false
                } else {
                    val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                    val file = File(dir, safeName)
                    FileOutputStream(file).use { it.write(content.toByteArray(Charsets.UTF_8)) }
                    runOnUiThread {
                        Toast.makeText(context, "Saved: ${file.name}", Toast.LENGTH_SHORT).show()
                    }
                    true
                }
            } catch (_: Exception) {
                false
            }
        }
    }
}
