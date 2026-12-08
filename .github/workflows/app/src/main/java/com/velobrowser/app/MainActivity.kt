package com.velobrowser.app

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.*
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import java.net.URLEncoder
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private lateinit var rootContainer: LinearLayout
    private lateinit var topBar: LinearLayout
    private lateinit var bottomBar: LinearLayout
    private lateinit var etUrl: EditText
    private lateinit var progressBar: ProgressBar
    private lateinit var webContainer: FrameLayout
    private lateinit var fullscreenContainer: FrameLayout
    private lateinit var btnTabs: Button
    private lateinit var txtShield: TextView

    private val tabs = mutableListOf<WebView>()
    private var currentTabIndex = 0
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    private var isDarkMode = false
    private var isDesktopMode = false
    private var isAdBlockEnabled = true
    private var blockedAdsCount = 0
    private var currentLang = "en"
    private var searchEngine = "https://www.google.com/search?q="

    private val adHosts = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "adnxs.com", "ads.yahoo.com", "amazon-adsystem.com", "taboola.com",
        "outbrain.com", "criteo.com", "pubmatic.com", "rubiconproject.com",
        "moatads.com", "scorecardresearch.com", "zedo.com", "popads.net",
        "propellerads.com", "adsterra.com", "mgid.com", "exoclick.com"
    )

    private val translations = mapOf(
        "en" to mapOf("hint" to "Search or enter website URL", "new_tab" to "New Tab", "incognito" to "Private Tab", "bookmarks" to "Bookmarks", "add_bookmark" to "Bookmark Page", "history" to "History", "desktop" to "Desktop Site", "dark_mode" to "Dark Theme", "adblock" to "Ad Shield", "language" to "Language", "search_engine" to "Search Engine", "clear_cache" to "Optimize RAM", "saved" to "Saved", "optimized" to "RAM Optimized"),
        "az" to mapOf("hint" to "Axtarış edin və ya sayt yazın", "new_tab" to "Yeni Vərəq", "incognito" to "Gizli Vərəq", "bookmarks" to "Əlfəcinlər", "add_bookmark" to "Yadda saxla", "history" to "Tarixçə", "desktop" to "Kompüter rejimi", "dark_mode" to "Qaranlıq tema", "adblock" to "Reklam Qoruyucusu", "language" to "Dil Seçimi", "search_engine" to "Axtarış Mühərriki", "clear_cache" to "RAM-ı Təmizlə", "saved" to "Yadda saxlanıldı", "optimized" to "RAM təmizləndi"),
        "tr" to mapOf("hint" to "Arama yapın veya adres girin", "new_tab" to "Yeni Sekme", "incognito" to "Gizli Sekme", "bookmarks" to "Yer İşaretleri", "add_bookmark" to "Sayfayı Kaydet", "history" to "Geçmiş", "desktop" to "Masaüstü Sitesi", "dark_mode" to "Karanlık Tema", "adblock" to "Reklam Kalkanı", "language" to "Dil Seçimi", "search_engine" to "Arama Motoru", "clear_cache" to "RAM Temizle", "saved" to "Kaydedildi", "optimized" to "RAM optimize edildi"),
        "ru" to mapOf("hint" to "Поиск или адрес сайта", "new_tab" to "Новая вкладка", "incognito" to "Приватная вкладка", "bookmarks" to "Закладки", "add_bookmark" to "В закладки", "history" to "История", "desktop" to "Версия для ПК", "dark_mode" to "Тёмная тема", "adblock" to "Блокировка рекламы", "language" to "Язык", "search_engine" to "Поисковик", "clear_cache" to "Очистить RAM", "saved" to "Сохранено", "optimized" to "RAM очищена")
    )

    private fun t(key: String): String = translations[currentLang]?.get(key) ?: translations["en"]?.get(key) ?: key

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        rootContainer = findViewById(R.id.rootContainer)
        topBar = findViewById(R.id.topBar)
        bottomBar = findViewById(R.id.bottomBar)
        etUrl = findViewById(R.id.etUrl)
        progressBar = findViewById(R.id.progressBar)
        webContainer = findViewById(R.id.webContainer)
        fullscreenContainer = findViewById(R.id.fullscreenContainer)
        btnTabs = findViewById(R.id.btnTabs)
        txtShield = findViewById(R.id.txtShield)

        setupControls()
        setupBackNavigation()
        createNewTab(intent?.dataString ?: "https://www.google.com", isPrivate = false)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createNewTab(url: String, isPrivate: Boolean) {
        val webView = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }
        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = !isPrivate
        settings.mediaPlaybackRequiresUserGesture = false
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        settings.cacheMode = if (isPrivate) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
        settings.userAgentString = if (isDesktopMode) {
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
        } else {
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, !isPrivate)

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                if (isAdBlockEnabled && request != null) {
                    val host = request.url.host?.lowercase(Locale.ROOT) ?: ""
                    if (adHosts.any { host == it || host.endsWith(".$it") }) {
                        blockedAdsCount++
                        return WebResourceResponse("text/plain", "utf-8", "".byteInputStream())
                    }
                }
                return super.shouldInterceptRequest(view, request)
            }
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val target = request?.url?.toString() ?: return false
                if (target.startsWith("http://") || target.startsWith("https://")) return false
                return try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target))); true } catch (e: Exception) { true }
            }
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (view == currentWebView() && url != null) {
                    if (!etUrl.hasFocus()) etUrl.setText(url)
                    progressBar.visibility = View.VISIBLE
                }
            }
            override fun onPageFinished(view: WebView?, url: String?) {
                if (view == currentWebView() && url != null) {
                    if (!etUrl.hasFocus()) etUrl.setText(url)
                    progressBar.visibility = View.GONE
                    if (!isPrivate) saveHistory(view?.title ?: url, url)
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (view == currentWebView()) {
                    progressBar.progress = newProgress
                    if (newProgress == 100) progressBar.visibility = View.GONE
                }
            }
            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (customView != null) { callback?.onCustomViewHidden(); return }
                customView = view; customViewCallback = callback
                fullscreenContainer.addView(view); fullscreenContainer.visibility = View.VISIBLE
                webContainer.visibility = View.GONE; topBar.visibility = View.GONE; bottomBar.visibility = View.GONE
            }
            override fun onHideCustomView() {
                if (customView == null) return
                fullscreenContainer.removeView(customView); customView = null
                fullscreenContainer.visibility = View.GONE; webContainer.visibility = View.VISIBLE
                topBar.visibility = View.VISIBLE; bottomBar.visibility = View.VISIBLE
                customViewCallback?.onCustomViewHidden()
            }
        }

        webView.setDownloadListener { downloadUrl, userAgent, contentDisposition, mimeType, _ ->
            try {
                val req = DownloadManager.Request(Uri.parse(downloadUrl)).apply {
                    setMimeType(mimeType); addRequestHeader("User-Agent", userAgent)
                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, URLUtil.guessFileName(downloadUrl, contentDisposition, mimeType))
                }
                (getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
                Toast.makeText(this, "Downloading...", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {}
        }

        tabs.add(webView)
        switchToTab(tabs.size - 1)
        loadInput(url)
    }

    private fun currentWebView(): WebView? = if (tabs.isNotEmpty() && currentTabIndex in tabs.indices) tabs[currentTabIndex] else null

    private fun switchToTab(index: Int) {
        if (index !in tabs.indices) return
        currentTabIndex = index
        webContainer.removeAllViews()
        webContainer.addView(tabs[index])
        etUrl.setText(tabs[index].url ?: "")
        btnTabs.text = tabs.size.toString()
    }

    private fun closeTab(index: Int) {
        if (tabs.size <= 1) { tabs[0].loadUrl("https://www.google.com"); return }
        val removed = tabs.removeAt(index); removed.stopLoading(); removed.destroy()
        switchToTab(if (currentTabIndex >= tabs.size) tabs.size - 1 else currentTabIndex)
    }

    private fun loadInput(raw: String) {
        val text = raw.trim()
        if (text.isEmpty()) return
        val finalUrl = when {
            text.startsWith("http://") || text.startsWith("https://") -> text
            text.contains(".") && !text.contains(" ") -> "https://$text"
            else -> searchEngine + URLEncoder.encode(text, "UTF-8")
        }
        currentWebView()?.loadUrl(finalUrl)
    }

    private fun setupControls() {
        etUrl.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_GO || (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)) {
                loadInput(etUrl.text.toString()); etUrl.clearFocus()
                (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(etUrl.windowToken, 0)
                true
            } else false
        }
        findViewById<ImageButton>(R.id.btnHome).setOnClickListener { loadInput("https://www.google.com") }
        findViewById<ImageButton>(R.id.btnRefresh).setOnClickListener { currentWebView()?.reload() }
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { currentWebView()?.let { if (it.canGoBack()) it.goBack() } }
        findViewById<ImageButton>(R.id.btnForward).setOnClickListener { currentWebView()?.let { if (it.canGoForward()) it.goForward() } }
        findViewById<ImageButton>(R.id.btnNewTab).setOnClickListener { createNewTab("https://www.google.com", false) }
        btnTabs.setOnClickListener { showTabsDialog() }
        findViewById<ImageButton>(R.id.btnBookmarks).setOnClickListener { showBookmarksDialog() }
        findViewById<ImageButton>(R.id.btnMenu).setOnClickListener { showBrowserMenu(it) }
    }

    private fun showBrowserMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        listOf(
            1 to t("new_tab"), 2 to t("incognito"), 3 to t("add_bookmark"), 4 to t("bookmarks"),
            5 to t("history"), 6 to "${t("desktop")}: ${if (isDesktopMode) "ON" else "OFF"}",
            7 to "${t("dark_mode")}: ${if (isDarkMode) "ON" else "OFF"}",
            8 to "${t("adblock")}: ${if (isAdBlockEnabled) "ON" else "OFF"}",
            9 to t("search_engine"), 10 to t("language"), 11 to t("clear_cache")
        ).forEach { (id, title) -> popup.menu.add(0, id, id, title) }

        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> createNewTab("https://www.google.com", false)
                2 -> createNewTab("https://duckduckgo.com", true)
                3 -> saveBookmark()
                4 -> showBookmarksDialog()
                5 -> showHistoryDialog()
                6 -> {
                    isDesktopMode = !isDesktopMode
                    currentWebView()?.let {
                        it.settings.userAgentString = if (isDesktopMode) "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36" else "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                        it.reload()
                    }
                }
                7 -> {
                    isDarkMode = !isDarkMode
                    val bg = if (isDarkMode) Color.parseColor("#111318") else Color.parseColor("#FFFFFF")
                    val fg = if (isDarkMode) Color.parseColor("#F3F4F6") else Color.parseColor("#111318")
                    rootContainer.setBackgroundColor(bg); topBar.setBackgroundColor(bg); bottomBar.setBackgroundColor(bg)
                    etUrl.setTextColor(fg); btnTabs.setTextColor(fg)
                }
                8 -> { isAdBlockEnabled = !isAdBlockEnabled; txtShield.alpha = if (isAdBlockEnabled) 1f else 0.35f }
                9 -> showSearchEngineDialog()
                10 -> showLanguageDialog()
                11 -> { tabs.forEach { it.clearCache(false) }; System.gc(); Toast.makeText(this, t("optimized"), Toast.LENGTH_SHORT).show() }
            }
            true
        }
        popup.show()
    }

    private fun showTabsDialog() {
        val titles = tabs.mapIndexed { idx, wv -> "${if (idx == currentTabIndex) "● " else ""}${wv.title?.take(30) ?: "Tab ${idx + 1}"}" }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Tabs (${tabs.size})").setItems(titles) { _, w -> switchToTab(w) }
            .setPositiveButton("+ ${t("new_tab")}") { _, _ -> createNewTab("https://www.google.com", false) }
            .setNegativeButton("Close") { _, _ -> closeTab(currentTabIndex) }.show()
    }

    private fun showLanguageDialog() {
        val langs = arrayOf("English" to "en", "Azərbaycan" to "az", "Türkçe" to "tr", "Русский" to "ru")
        AlertDialog.Builder(this).setTitle(t("language")).setItems(langs.map { it.first }.toTypedArray()) { _, w ->
            currentLang = langs[w].second; etUrl.hint = t("hint")
        }.show()
    }

    private fun showSearchEngineDialog() {
        val engines = arrayOf("Google" to "https://www.google.com/search?q=", "Bing" to "https://www.bing.com/search?q=", "DuckDuckGo" to "https://duckduckgo.com/?q=", "YouTube" to "https://m.youtube.com/results?search_query=")
        AlertDialog.Builder(this).setTitle(t("search_engine")).setItems(engines.map { it.first }.toTypedArray()) { _, w -> searchEngine = engines[w].second }.show()
    }

    private fun saveBookmark() {
        val wv = currentWebView() ?: return
        val prefs = getSharedPreferences("velo_data", Context.MODE_PRIVATE)
        val arr = JSONArray(prefs.getString("bookmarks", "[]"))
        arr.put("${wv.title ?: wv.url}|||${wv.url}")
        prefs.edit().putString("bookmarks", arr.toString()).apply()
        Toast.makeText(this, t("saved"), Toast.LENGTH_SHORT).show()
    }

    private fun showBookmarksDialog() {
        val prefs = getSharedPreferences("velo_data", Context.MODE_PRIVATE)
        val arr = JSONArray(prefs.getString("bookmarks", "[]"))
        val list = mutableListOf("YouTube|||https://m.youtube.com", "Google|||https://www.google.com")
        for (i in 0 until arr.length()) list.add(arr.getString(i))
        AlertDialog.Builder(this).setTitle(t("bookmarks")).setItems(list.map { it.substringBefore("|||") }.toTypedArray()) { _, w -> loadInput(list[w].substringAfter("|||")) }.show()
    }

    private fun saveHistory(title: String, url: String) {
        val prefs = getSharedPreferences("velo_data", Context.MODE_PRIVATE)
        val arr = JSONArray(prefs.getString("history", "[]"))
        arr.put("$title|||$url")
        while (arr.length() > 50) arr.remove(0)
        prefs.edit().putString("history", arr.toString()).apply()
    }

    private fun showHistoryDialog() {
        val prefs = getSharedPreferences("velo_data", Context.MODE_PRIVATE)
        val arr = JSONArray(prefs.getString("history", "[]"))
        val list = mutableListOf<String>()
        for (i in arr.length() - 1 downTo 0) list.add(arr.getString(i))
        if (list.isEmpty()) return
        AlertDialog.Builder(this).setTitle(t("history")).setItems(list.map { it.substringBefore("|||") }.toTypedArray()) { _, w -> loadInput(list[w].substringAfter("|||")) }.show()
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (customView != null) { currentWebView()?.webChromeClient?.onHideCustomView(); return }
                val wv = currentWebView()
                if (wv != null && wv.canGoBack()) wv.goBack() else if (tabs.size > 1) closeTab(currentTabIndex) else finish()
            }
        })
    }
}
