package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

// Top-level constants (Bahar declared for easy customization)
private const val APK_DOWNLOAD_URL = "https://ais-pre-55x34ebexjmbylu5iwyqub-954028142391.asia-southeast1.run.app/app.apk"
private const val APK_PAGE_URL = "https://ais-pre-55x34ebexjmbylu5iwyqub-954028142391.asia-southeast1.run.app"

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebStreamScreen(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val serverList = remember {
        listOf(
            "https://hdmovie2r.salon/",
            "https://hdmovie2a.org/",
            "https://newhdmovie2.top/",
            "https://hdmovie2.co/",
            "https://hdmoviego.com/"
        )
    }
    var currentBaseUrl by remember { mutableStateOf(serverList[0]) }
    var showServerSelectorDialog by remember { mutableStateOf(false) }
    
    // Connection and block error indicators to prevent a silent black screen
    var hasError by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    
    // Maintain WebView reference
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    
    // States for browser and custom visual theme
    var canGoBack by remember { mutableStateOf(false) }
    var currentUrl by remember { mutableStateOf(currentBaseUrl) }
    var loadingProgress by remember { mutableStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    
    // Search feature states
    var isSearching by remember { mutableStateOf(false) }
    var searchQueryText by remember { mutableStateOf("") }
    
    // Fullscreen custom view support for native video streaming inside the app!
    var customView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    // In-app downloads integration states
    var showDownloadsSheet by remember { mutableStateOf(false) }
    var showDownloadOptionsDialog by remember { mutableStateOf(false) }
    var pendingDownloadUrl by remember { mutableStateOf("") }
    var pendingUserAgent by remember { mutableStateOf("") }
    var pendingContentDisposition by remember { mutableStateOf("") }
    var pendingMimetype by remember { mutableStateOf("") }
    var detectedVideoUrl by remember { mutableStateOf("") }
    var showManualDownloadDialog by remember { mutableStateOf(false) }
    var manualDownloadUrl by remember { mutableStateOf("") }
    var manualFileName by remember { mutableStateOf("") }
    var showApkDownloadDialog by remember { mutableStateOf(false) }

    val downloadTasks by AppDownloadManager.tasks.collectAsState()
    val activeDownloadsCount = remember(downloadTasks) {
        downloadTasks.count { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.PENDING }
    }

    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        AppDownloadManager.initialize(context)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(currentBaseUrl) {
        webViewInstance?.loadUrl(currentBaseUrl, mapOf("X-Requested-With" to ""))
    }

    // Intercept hardware/system back button
    BackHandler(enabled = customView != null || canGoBack || isSearching || showDownloadsSheet) {
        if (customView != null) {
            // Exit fullscreen video natively
            customViewCallback?.onCustomViewHidden()
            customView = null
            customViewCallback = null
        } else if (showDownloadsSheet) {
            showDownloadsSheet = false
        } else if (isSearching) {
            isSearching = false
            searchQueryText = ""
        } else if (canGoBack) {
            webViewInstance?.goBack()
        }
    }

    // Clean, non-aggressive script that blocks popup ads, transparent overlays, and ad banners without hiding main content wrappers
    val nativeUIInjectionScript = """
        (function() {
            // 1. Overwrite window.open to prevent popup advertisement redirects!
            try {
                window.open = function() { return null; };
            } catch(e) {}

            // 2. Suppress alerts/confirms that ad scripts sometimes use to lock the screen
            try {
                window.alert = function() {};
                window.confirm = function() { return true; };
            } catch(e) {}

            // 3. Keep website layout intact, but hide actual ad frames/containers
            var css = `
                .ads, .ad, .advertisement, [id*="ad-"], [class*="ad-"], [id*="ad_"], [class*="ad_"], 
                .banner-ads, .floating-ads, .popads, [class*="popunder"], [id*="popunder"],
                iframe[src*="ad"], iframe[src*="googleads"], iframe[src*="adsterra"], iframe[src*="exoclick"],
                .telegram-banner, .telegram-link, .join-telegram, .tg-channel
                { display: none !important; visibility: hidden !important; height: 0 !important; width: 0 !important; opacity: 0 !important; pointer-events: none !important; }
            `;
            
            try {
                var style = document.getElementById('ad-style-blocker');
                if (!style) {
                    style = document.createElement('style');
                    style.id = 'ad-style-blocker';
                    var target = document.head || document.documentElement || document.body;
                    if (target) {
                        target.appendChild(style);
                    }
                }
                if (style) {
                    style.innerHTML = css;
                }
            } catch(e) {}

            // 4. Periodically clean transparent click-jacking overlays over video players
            function cleanOverlays() {
                try {
                    // Remove divs that are completely transparent, have high z-index, and cover the whole screen/player
                    var divs = document.querySelectorAll('div');
                    divs.forEach(function(div) {
                        try {
                            var style = window.getComputedStyle(div);
                            if (style.position === 'fixed' || style.position === 'absolute') {
                                var zIndex = parseInt(style.zIndex);
                                if (zIndex > 100) {
                                    // If it covers a large portion of the screen and has no visible content or is transparent
                                    var width = div.offsetWidth;
                                    var height = div.offsetHeight;
                                    if (width > 200 && height > 200) {
                                        var bg = style.backgroundColor;
                                        var opacity = parseFloat(style.opacity);
                                        // Check if it looks like a transparent blocker overlay
                                        if (bg.indexOf('rgba(0, 0, 0, 0)') !== -1 || bg === 'transparent' || opacity === 0 || opacity < 0.1) {
                                            // Make sure it doesn't contain actual video elements before removing
                                            if (!div.querySelector('video') && !div.querySelector('iframe')) {
                                                div.parentNode.removeChild(div);
                                            }
                                        }
                                    }
                                }
                            }
                        } catch(e) {}
                    });
                } catch(e) {}
            }

            setInterval(cleanOverlays, 500);
        })();
    """.trimIndent()

    // Stealth bypass script to mask WebView indicators and pass Cloudflare Turnstile human verification seamlessly
    val stealthBypassScript = """
        (function() {
            // 1. Override navigator.webdriver to false/undefined to bypass automated bot detection
            try {
                Object.defineProperty(navigator, 'webdriver', {
                    get: () => undefined
                });
            } catch (e) {}

            // 2. Mock window.chrome to look like an authentic Google Chrome browser
            try {
                if (!window.chrome) {
                    window.chrome = {
                        app: {
                            isInstalled: false,
                            InstallState: { DISABLED: 'disabled', INSTALLED: 'installed', NOT_INSTALLED: 'not_installed' },
                            RunningState: { CANNOT_RUN: 'cannot_run', RUNNING: 'running', READY_TO_RUN: 'ready_to_run' }
                        },
                        runtime: {
                            OnInstalledReason: { CHROME_UPDATE: 'chrome_update', INSTALL: 'install', SHARED_MODULE_UPDATE: 'shared_module_update', UPDATE: 'update' },
                            OnRestartRequiredReason: { APP_UPDATE: 'app_update', OS_UPDATE: 'os_update', PERIODIC: 'periodic' },
                            PlatformArch: { ARM: 'arm', ARM64: 'arm64', MIPS: 'mips', MIPS64: 'mips64', X86_32: 'x86-32', X86_64: 'x86-64' },
                            PlatformNaclArch: { ARM: 'arm', MIPS: 'mips', MIPS64: 'mips64', X86_32: 'x86-32', X86_64: 'x86-64' },
                            PlatformOs: { ANDROID: 'android', CROS: 'cros', LINUX: 'linux', MAC: 'mac', OPENBSD: 'openbsd', WIN: 'win' },
                            RequestUpdateCheckStatus: { NO_UPDATE: 'no_update', THROTTLED: 'throttled', UPDATE_AVAILABLE: 'update_available' }
                        }
                    };
                }
            } catch (e) {}

            // 3. Mock navigator.userAgentData to bypass newer anti-bot check platforms
            try {
                if (!navigator.userAgentData) {
                    const mockUserAgentData = {
                        brands: [
                            { brand: 'Not/A)Brand', version: '8' },
                            { brand: 'Chromium', version: '126' },
                            { brand: 'Google Chrome', version: '126' }
                        ],
                        mobile: true,
                        platform: 'Android',
                        getHighEntropyValues: function(hints) {
                            return Promise.resolve({
                                brands: [
                                    { brand: 'Not/A)Brand', version: '8' },
                                    { brand: 'Chromium', version: '126' },
                                    { brand: 'Google Chrome', version: '126' }
                                ],
                                mobile: true,
                                platform: 'Android',
                                platformVersion: '10.0',
                                architecture: 'arm',
                                bitness: '64',
                                model: 'Pixel 6'
                            });
                        }
                    };
                    Object.defineProperty(navigator, 'userAgentData', {
                        get: () => mockUserAgentData
                    });
                }
            } catch (e) {}

            // 4. Mock navigator.plugins to avoid empty list which flags WebView
            try {
                if (!navigator.plugins || navigator.plugins.length === 0) {
                    const mockPlugins = [
                        { name: "PDF Viewer", filename: "internal-pdf-viewer", description: "Portable Document Format" },
                        { name: "Chrome PDF Viewer", filename: "internal-pdf-viewer", description: "Portable Document Format" },
                        { name: "Chromium PDF Viewer", filename: "internal-pdf-viewer", description: "Portable Document Format" }
                    ];
                    Object.defineProperty(navigator, 'plugins', {
                        get: () => mockPlugins
                    });
                }
            } catch (e) {}

            // 5. Override WebGL vendor and renderer parameters to match real mobile Qualcomm/Mali GPUs
            try {
                const getParameter = WebGLRenderingContext.prototype.getParameter;
                WebGLRenderingContext.prototype.getParameter = function(parameter) {
                    if (parameter === 37445) { // UNMASKED_VENDOR_WEBGL
                        return "Google Inc. (Qualcomm)";
                    }
                    if (parameter === 37446) { // UNMASKED_RENDERER_WEBGL
                        return "ANGLE (Qualcomm, Adreno (TM) 740, OpenGL ES 3.2)";
                    }
                    return getParameter.call(this, parameter);
                };
            } catch (e) {}

            // 6. Mock hardware concurrency, device memory and common user settings to look standard
            try {
                if (!navigator.deviceMemory) {
                    Object.defineProperty(navigator, 'deviceMemory', { get: () => 8 });
                }
                if (!navigator.hardwareConcurrency) {
                    Object.defineProperty(navigator, 'hardwareConcurrency', { get: () => 8 });
                }
                Object.defineProperty(navigator, 'languages', {
                    get: () => ['en-US', 'en']
                });
            } catch (e) {}

            // 7. Auto-click and solve Cloudflare Turnstile if present
            try {
                setInterval(function() {
                    // Try to find iframes that are related to Cloudflare challenge / Turnstile
                    var iframes = document.querySelectorAll('iframe[src*="challenges.cloudflare.com"]');
                    iframes.forEach(function(iframe) {
                        try {
                            // If we can read content (same origin or after origin relax)
                            var doc = iframe.contentDocument || iframe.contentWindow.document;
                            if (doc) {
                                var checkbox = doc.querySelector('input[type="checkbox"]') || doc.querySelector('#challenge-stage') || doc.querySelector('.mark');
                                if (checkbox) {
                                    checkbox.click();
                                }
                            }
                        } catch(innerErr) {
                            // Cross-origin restriction might block direct reading, so we can set focus or trigger simulated tap on the center
                            iframe.focus();
                            // Dispatch standard event on parent container to trigger interaction
                            var rect = iframe.getBoundingClientRect();
                            var event = new MouseEvent('click', {
                                view: window,
                                bubbles: true,
                                cancelable: true,
                                clientX: rect.left + (rect.width / 2),
                                clientY: rect.top + (rect.height / 2)
                            });
                            iframe.dispatchEvent(event);
                        }
                    });
                }, 1000);
            } catch (e) {}
        })();
    """.trimIndent()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Sleek, Premium OTT Top Bar (No browser address bar or lock icons)
            Surface(
                tonalElevation = 6.dp,
                color = Color(0xFF121212),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .statusBarsPadding()
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSearching) {
                            // Close search button on the left of search box
                            IconButton(
                                onClick = {
                                    isSearching = false
                                    searchQueryText = ""
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("search_close_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Close Search",
                                    tint = Color.White
                                )
                            }

                            Spacer(modifier = Modifier.width(4.dp))

                            // Custom Premium M3 Search TextField
                            TextField(
                                value = searchQueryText,
                                onValueChange = { searchQueryText = it },
                                placeholder = {
                                    Text(
                                        text = "Search movies, series...",
                                        color = Color.White.copy(alpha = 0.5f),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("search_input_field"),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                                singleLine = true,
                                trailingIcon = {
                                    if (searchQueryText.isNotEmpty()) {
                                        IconButton(onClick = { searchQueryText = "" }) {
                                            Icon(
                                                imageVector = Icons.Default.Clear,
                                                contentDescription = "Clear",
                                                tint = Color.White.copy(alpha = 0.6f)
                                            )
                                        }
                                    }
                                },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color(0xFF1E1E1E),
                                    unfocusedContainerColor = Color(0xFF1E1E1E),
                                    focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    cursorColor = MaterialTheme.colorScheme.primary
                                ),
                                shape = RoundedCornerShape(24.dp),
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    imeAction = androidx.compose.ui.text.input.ImeAction.Search
                                ),
                                keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                                    onSearch = {
                                        if (searchQueryText.isNotBlank()) {
                                            try {
                                                val encoded = java.net.URLEncoder.encode(searchQueryText, "UTF-8")
                                                webViewInstance?.loadUrl("https://hdmovie2r.salon/?s=$encoded")
                                            } catch (e: Exception) {
                                                e.printStackTrace()
                                            }
                                        }
                                    }
                                )
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            // Search trigger button on the right
                            IconButton(
                                onClick = {
                                    if (searchQueryText.isNotBlank()) {
                                        try {
                                            val encoded = java.net.URLEncoder.encode(searchQueryText, "UTF-8")
                                            webViewInstance?.loadUrl("https://hdmovie2r.salon/?s=$encoded")
                                        } catch (e: Exception) {
                                            e.printStackTrace()
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("search_submit_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Submit Search",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else {
                            // Left Section: Elegant Back arrow or App Icon depending on depth state
                            if (canGoBack) {
                                IconButton(
                                    onClick = { webViewInstance?.goBack() },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("browser_back")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        tint = Color.White
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Movie,
                                    contentDescription = "OTT Logo",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                            }

                            // App Title styled with visual accents
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(style = SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) {
                                        append("ALL OTT ")
                                    }
                                    withStyle(style = SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)) {
                                        append("STREAMER")
                                    }
                                },
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )

                            // Native manual / auto-detected Download Button
                            IconButton(
                                onClick = {
                                    manualDownloadUrl = if (detectedVideoUrl.isNotEmpty()) detectedVideoUrl else currentUrl
                                    val guessed = android.webkit.URLUtil.guessFileName(manualDownloadUrl, null, null)
                                    manualFileName = if (guessed.isNotEmpty() && guessed != "downloadfile.bin") guessed else "movie_${System.currentTimeMillis()}.mp4"
                                    showManualDownloadDialog = true
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("download_movie_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = "Download Video",
                                    tint = if (detectedVideoUrl.isNotEmpty()) MaterialTheme.colorScheme.primary else Color.White
                                )
                            }

                            Spacer(modifier = Modifier.width(4.dp))

                            // Native Downloads Manager button with status badge
                            IconButton(
                                onClick = { showDownloadsSheet = true },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("downloads_trigger")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (activeDownloadsCount > 0) {
                                            Badge(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = Color.Black
                                            ) {
                                                Text(
                                                    text = activeDownloadsCount.toString(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Folder,
                                        contentDescription = "In-App Downloads",
                                        tint = if (activeDownloadsCount > 0) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.8f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(4.dp))

                            // Download APK / Update App button
                            IconButton(
                                onClick = { showApkDownloadDialog = true },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("apk_download_trigger")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Android,
                                    contentDescription = "Download APK / Update App",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            Spacer(modifier = Modifier.width(4.dp))

                            // Switch Server / Proxy button
                            IconButton(
                                onClick = { showServerSelectorDialog = true },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("server_select_trigger")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Dns,
                                    contentDescription = "Switch Server / Proxy",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }

                            Spacer(modifier = Modifier.width(4.dp))

                            // Native Search Activation button
                            IconButton(
                                onClick = { isSearching = true },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("search_trigger")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search movies",
                                    tint = Color.White.copy(alpha = 0.8f)
                                )
                            }

                            Spacer(modifier = Modifier.width(4.dp))

                            // Refresh stream feed button
                            IconButton(
                                onClick = {
                                    val currentUrl = webViewInstance?.url
                                    if (currentUrl != null) {
                                        webViewInstance?.loadUrl(currentUrl, mapOf("X-Requested-With" to ""))
                                    } else {
                                        webViewInstance?.reload()
                                    }
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("browser_reload")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Refresh Feed",
                                    tint = Color.White.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }

                    // Native Linear Loading Progress Bar
                    if (isLoading) {
                        LinearProgressIndicator(
                            progress = { loadingProgress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = Color.Transparent
                        )
                    } else {
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
            }

            // 2. Content view wrapper
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF121212))
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            
                            setBackgroundColor(android.graphics.Color.parseColor("#121212"))

                            // Enable global cookies and third-party cookies crucial for Cloudflare Turnstile inside iframes
                            val currentWebView = this
                            android.webkit.CookieManager.getInstance().apply {
                                setAcceptCookie(true)
                                setAcceptThirdPartyCookies(currentWebView, true)
                            }

                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                cacheMode = WebSettings.LOAD_DEFAULT
                                databaseEnabled = true
                                loadsImagesAutomatically = true
                                javaScriptCanOpenWindowsAutomatically = true
                                mediaPlaybackRequiresUserGesture = false
                                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                setSupportMultipleWindows(false) // Handle all pages and validation frames inside a single window

                                // Use the official frozen standard Google Chrome Android User Agent to bypass browser fingerprint blocks
                                userAgentString = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                            }

                            webViewClient = object : WebViewClient() {
                                private var lastAttemptedUrl: String? = null

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    super.onPageStarted(view, url, favicon)
                                    isLoading = true
                                    url?.let { currentUrl = it }
                                    canGoBack = view?.canGoBack() ?: false
                                    
                                    // Inject stealth bypass script to mask WebView before other scripts run
                                    view?.evaluateJavascript(stealthBypassScript, null)
                                    // Proactively inject formatting scripts as soon as page begins loading
                                    view?.evaluateJavascript(nativeUIInjectionScript, null)
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    isLoading = false
                                    url?.let { currentUrl = it }
                                    canGoBack = view?.canGoBack() ?: false
                                    
                                    // Reinforce stealth bypass scripts
                                    view?.evaluateJavascript(stealthBypassScript, null)
                                    // Inject formatting script after rendering is finalized
                                    view?.evaluateJavascript(nativeUIInjectionScript, null)
                                }

                                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                    super.doUpdateVisitedHistory(view, url, isReload)
                                    canGoBack = view?.canGoBack() ?: false
                                }

                                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                                    val url = request?.url?.toString() ?: return null
                                    val host = request.url?.host ?: ""
                                    val lowercaseUrl = url.lowercase()

                                    // List of known ad, popup, and tracker domains/scripts
                                    val adHostKeywords = listOf(
                                        "adservice", "googleads", "doubleclick", "adsterra", "exoclick", "popads", "popcash", 
                                        "onclickads", "mgid", "outbrain", "taboola", "propellerads", "yandex.ru/clck", "histats",
                                        "adsystem", "onclick", "bet", "game", "traffic", "promo", "rebrand", "redirect", "click", "popunder"
                                    )

                                    val adUrlKeywords = listOf(
                                        "adsterra", "exoclick", "popads", "popcash", "propellerads", "onclickads", "popunder"
                                    )

                                    // Generic keywords should only be matched against the HOST, never the whole URL path (as "click", "redirect", "game" are common URL tokens)
                                    val isAd = adHostKeywords.any { host.contains(it) } || adUrlKeywords.any { lowercaseUrl.contains(it) }

                                    // Ensure we do NOT block genuine movie sources, players, scripts, or cloudflare scripts
                                    val isMovieSourceOrPlayer = lowercaseUrl.contains("hdmovie") || 
                                                                lowercaseUrl.contains("filemoon") || 
                                                                lowercaseUrl.contains("mixdrop") || 
                                                                lowercaseUrl.contains("dood") || 
                                                                lowercaseUrl.contains("voe") || 
                                                                lowercaseUrl.contains("vidsrc") || 
                                                                lowercaseUrl.contains("vidplay") || 
                                                                lowercaseUrl.contains("vidlink") ||
                                                                lowercaseUrl.contains("superembed") ||
                                                                lowercaseUrl.contains("streamtape") ||
                                                                lowercaseUrl.contains("upstream") ||
                                                                lowercaseUrl.contains("play") ||
                                                                lowercaseUrl.contains("video") ||
                                                                lowercaseUrl.contains("wolfstream") ||
                                                                lowercaseUrl.contains("vidguard") ||
                                                                lowercaseUrl.contains("doodstream") ||
                                                                lowercaseUrl.contains("cloudflare")

                                    if (isMovieSourceOrPlayer) {
                                        val isVideoStream = lowercaseUrl.contains(".mp4") || 
                                                            lowercaseUrl.contains(".mkv") || 
                                                            lowercaseUrl.contains(".m3u8") || 
                                                            lowercaseUrl.contains("/video/") || 
                                                            lowercaseUrl.contains("/stream/") ||
                                                            lowercaseUrl.contains("play")
                                        if (isVideoStream) {
                                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                                detectedVideoUrl = url
                                            }
                                        }
                                    }

                                    if (isAd && !isMovieSourceOrPlayer) {
                                        // Return empty data block stream to cleanly prevent script/image loading
                                        return WebResourceResponse(
                                            "text/plain", 
                                            "UTF-8", 
                                            java.io.ByteArrayInputStream("".toByteArray())
                                        )
                                    }

                                    return super.shouldInterceptRequest(view, request)
                                }

                                 override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val url = request?.url?.toString() ?: return false
                                    val host = request.url?.host ?: ""
                                    
                                    val lowercaseUrl = url.lowercase()
                                    
                                    // 1. Handle non-http/https custom deep link schemes (intent://, market://, tg://, etc.)
                                    // Many movie sites trigger play store / app redirects which crash or exit WebView if not intercepted!
                                    if (!url.startsWith("http://") && !url.startsWith("https://")) {
                                        try {
                                            val intent = android.content.Intent.parseUri(url, android.content.Intent.URI_INTENT_SCHEME)
                                            if (intent != null) {
                                                view?.context?.startActivity(intent)
                                            }
                                        } catch (e: Exception) {
                                            e.printStackTrace()
                                        }
                                        return true // Intercept completely so WebView doesn't crash trying to load it
                                    }
                                    
                                    // 2. Allow downloads
                                    val isDownload = lowercaseUrl.endsWith(".apk") || 
                                                     lowercaseUrl.endsWith(".mp4") || 
                                                     lowercaseUrl.endsWith(".mkv") || 
                                                     lowercaseUrl.endsWith(".zip") || 
                                                     lowercaseUrl.endsWith(".rar") ||
                                                     lowercaseUrl.contains("/download") ||
                                                     lowercaseUrl.contains("apk-download")
                                    
                                    if (isDownload) {
                                        return false // Allow WebView to trigger DownloadListener
                                    }

                                    // Prevent infinite reload/intercept loops on the same URL
                                    if (url == lastAttemptedUrl) {
                                        return false // Let it load naturally to prevent infinite loop
                                    }

                                    // 3. Robust Stream/Ad Filter
                                    val isMainFrame = request.isForMainFrame
                                    
                                    // Broad whitelist for streaming, players, and core resources
                                    val allowedKeywords = listOf(
                                        "hdmovie", "salon", "embed", "player", "filemoon", "mixdrop", 
                                        "dood", "voe", "stream", "vidsrc", "vidplay", "vidlink", 
                                        "superembed", "streamtape", "upstream", "play", "video",
                                        "wolfstream", "vidguard", "doodstream", "gogo", "anime", 
                                        "cartoon", "series", "movies", "cloudflare", "googleapis",
                                        "unpkg", "jquery", "bootstrap"
                                    )
                                    
                                    val isHostAllowed = allowedKeywords.any { host.contains(it) || url.contains(it) }

                                    if (isMainFrame) {
                                        // For the main frame, prevent redirects to typical ad networks/spam keywords
                                        val isAdOrSpam = host.contains("ad") || 
                                                         host.contains("pop") || 
                                                         host.contains("click") || 
                                                         host.contains("bet") || 
                                                         host.contains("game") || 
                                                         host.contains("doubleclick") || 
                                                         host.contains("redirect") ||
                                                         host.contains("traffic") ||
                                                         host.contains("promo") ||
                                                         host.contains("rebrand") ||
                                                         lowercaseUrl.contains("congrat") ||
                                                         lowercaseUrl.contains("bonus") ||
                                                         lowercaseUrl.contains("lucky") ||
                                                         lowercaseUrl.contains("win") ||
                                                         lowercaseUrl.contains("withdraw") ||
                                                         lowercaseUrl.contains("transfer")
                                                         
                                        if (isAdOrSpam) {
                                            return true // Block popup ad redirecting the main page
                                        }
                                        
                                        // Force allowed main frame loads to strip X-Requested-With header to bypass Cloudflare (GET requests only)
                                        val isGetRequest = request?.method?.equals("GET", ignoreCase = true) == true
                                        if (isGetRequest && (host.contains("hdmovie") || host.contains("salon") || isHostAllowed)) {
                                            lastAttemptedUrl = url
                                            val extraHeaders = HashMap<String, String>()
                                            request.requestHeaders?.let { extraHeaders.putAll(it) }
                                            extraHeaders["X-Requested-With"] = ""
                                            view?.loadUrl(url, extraHeaders)
                                            return true
                                        }
                                        
                                        return false // Let other legitimate redirects or pages load naturally instead of blocking them!
                                    } else {
                                        // For iframes/subresources (like ads or scripts inside the page)
                                        val isAdResource = host.contains("adsystem") || 
                                                           host.contains("adservice") || 
                                                           host.contains("popads") || 
                                                           host.contains("adsterra") || 
                                                           host.contains("exoclick") || 
                                                           host.contains("onclick") || 
                                                           host.contains("mgid") || 
                                                           host.contains("outbrain") || 
                                                           host.contains("taboola") || 
                                                           host.contains("doubleclick")
                                                           
                                        if (isAdResource) {
                                            return true // Block ad iframe completely
                                        }
                                        
                                        // Let players or allowed scripts/assets load inside iframes
                                        if (isHostAllowed) {
                                            return false
                                        }
                                        
                                        // Default: let subresources load so CSS/JS/images don't break
                                        return false
                                    }
                                }
                            }

                            // Enable direct file and APK downloads from web streams (shows interactive dialog)
                            setDownloadListener { url, userAgent, contentDisposition, mimetype, contentLength ->
                                pendingDownloadUrl = url
                                pendingUserAgent = userAgent ?: ""
                                pendingContentDisposition = contentDisposition ?: ""
                                pendingMimetype = mimetype ?: ""
                                showDownloadOptionsDialog = true
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    super.onProgressChanged(view, newProgress)
                                    loadingProgress = newProgress
                                    
                                    // Inject stealth script as early as possible during page construction
                                    if (newProgress > 10) {
                                        view?.evaluateJavascript(stealthBypassScript, null)
                                    }
                                    
                                    // Inject stylesheet repeatedly at incremental steps to prevent element flashing
                                    if (newProgress > 15) {
                                        view?.evaluateJavascript(nativeUIInjectionScript, null)
                                    }
                                }

                                // Handle popup window block natively
                                override fun onCreateWindow(
                                    view: WebView?,
                                    isDialog: Boolean,
                                    isUserGesture: Boolean,
                                    resultMsg: android.os.Message?
                                ): Boolean {
                                    // Block popup window creation natively
                                    return false
                                }

                                // Handle fullscreen player support smoothly (native overlay)
                                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                    super.onShowCustomView(view, callback)
                                    if (customView != null) {
                                        callback?.onCustomViewHidden()
                                        return
                                    }
                                    customView = view
                                    customViewCallback = callback
                                    
                                    // Auto-rotate to sensor landscape for immersive cinematic movie viewing!
                                    try {
                                        val activity = context as? android.app.Activity
                                        activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                    }
                                }

                                override fun onHideCustomView() {
                                    super.onHideCustomView()
                                    customView = null
                                    customViewCallback = null
                                    
                                    // Restore orientation to unspecified/portrait when leaving fullscreen movie!
                                    try {
                                        val activity = context as? android.app.Activity
                                        activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                    }
                                }
                            }

                            loadUrl(currentBaseUrl, mapOf("X-Requested-With" to ""))
                            webViewInstance = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // 3. Immersive Overlay for Fullscreen Web Video Players
        AnimatedVisibility(
            visible = customView != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            customView?.let { activeVideoView ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                (activeVideoView.parent as? ViewGroup)?.removeView(activeVideoView)
                                addView(
                                    activeVideoView,
                                    FrameLayout.LayoutParams(
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                        FrameLayout.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Floating player controls row gracefully at top-right
                    Row(
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(16.dp)
                            .align(Alignment.TopEnd),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Fullscreen player Video Download button
                        IconButton(
                            onClick = {
                                manualDownloadUrl = if (detectedVideoUrl.isNotEmpty()) detectedVideoUrl else currentUrl
                                val guessed = android.webkit.URLUtil.guessFileName(manualDownloadUrl, null, null)
                                manualFileName = if (guessed.isNotEmpty() && guessed != "downloadfile.bin") guessed else "movie_${System.currentTimeMillis()}.mp4"
                                showManualDownloadDialog = true
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50))
                                .testTag("player_download_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = "Download Video",
                                tint = if (detectedVideoUrl.isNotEmpty()) MaterialTheme.colorScheme.primary else Color.White
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        // Rotation toggle button
                        IconButton(
                            onClick = {
                                try {
                                    val activity = context as? android.app.Activity
                                    val currentOrientation = activity?.requestedOrientation
                                    if (currentOrientation == android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE ||
                                        currentOrientation == android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
                                        activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                    } else {
                                        activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                    }
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50))
                                .testTag("player_rotate_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ScreenRotation,
                                contentDescription = "Rotate Screen",
                                tint = Color.White
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        // Close exit option
                        IconButton(
                            onClick = {
                                customViewCallback?.onCustomViewHidden()
                                customView = null
                                customViewCallback = null
                                try {
                                    val activity = context as? android.app.Activity
                                    activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50))
                                .testTag("player_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Exit Fullscreen",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }

        // 4. Download Options Decision Dialog
        if (showDownloadOptionsDialog) {
            AlertDialog(
                onDismissRequest = { showDownloadOptionsDialog = false },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Download Link Intercepted",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "Download Movie/File", fontWeight = FontWeight.Bold)
                    }
                },
                text = {
                    Column {
                        Text(
                            text = android.webkit.URLUtil.guessFileName(pendingDownloadUrl, pendingContentDisposition, pendingMimetype),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Choose how you would like to download. In-App downloader supports speed tracking and native offline movie play right inside the app!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showDownloadOptionsDialog = false
                            AppDownloadManager.startDownload(
                                context = context,
                                url = pendingDownloadUrl,
                                userAgent = pendingUserAgent,
                                contentDisposition = pendingContentDisposition,
                                mimetype = pendingMimetype
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("In-App Download", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showDownloadOptionsDialog = false
                            try {
                                val request = android.app.DownloadManager.Request(android.net.Uri.parse(pendingDownloadUrl)).apply {
                                    setMimeType(pendingMimetype)
                                    val cookies = android.webkit.CookieManager.getInstance().getCookie(pendingDownloadUrl)
                                    addRequestHeader("cookie", cookies)
                                    addRequestHeader("User-Agent", pendingUserAgent)
                                    setDescription("Downloading stream/file...")
                                    setTitle(android.webkit.URLUtil.guessFileName(pendingDownloadUrl, pendingContentDisposition, pendingMimetype))
                                    allowScanningByMediaScanner()
                                    setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                    setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, android.webkit.URLUtil.guessFileName(pendingDownloadUrl, pendingContentDisposition, pendingMimetype))
                                }
                                val dm = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
                                dm.enqueue(request)
                                android.widget.Toast.makeText(context, "System download started...", android.widget.Toast.LENGTH_SHORT).show()
                            } catch (e: Exception) {
                                android.widget.Toast.makeText(context, "System download failed: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Text("System Downloader", color = MaterialTheme.colorScheme.primary)
                    }
                },
                containerColor = Color(0xFF1E1E1E),
                titleContentColor = Color.White,
                textContentColor = Color.White
            )
        }

        // 5. In-App Downloads Management Panel Overlay
        if (showDownloadsSheet) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                color = Color(0xFF121212)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header of Downloads screen
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { showDownloadsSheet = false }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close Downloads",
                                tint = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "My Offline Downloads",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                manualDownloadUrl = if (detectedVideoUrl.isNotEmpty()) detectedVideoUrl else currentUrl
                                val guessed = android.webkit.URLUtil.guessFileName(manualDownloadUrl, null, null)
                                manualFileName = if (guessed.isNotEmpty() && guessed != "downloadfile.bin") guessed else "movie_${System.currentTimeMillis()}.mp4"
                                showManualDownloadDialog = true
                            },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add Download Link",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Split into active and completed lists
                    val activeList = downloadTasks.filter { it.status != DownloadStatus.COMPLETED }
                    val completedList = downloadTasks.filter { it.status == DownloadStatus.COMPLETED }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        if (activeList.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Active Downloads (${activeList.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            }
                            items(activeList, key = { it.id }) { task ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp)
                                        .background(Color(0xFF1E1E1E), RoundedCornerShape(12.dp))
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = "Downloading",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = task.fileName,
                                            color = Color.White,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        LinearProgressIndicator(
                                            progress = { task.progress },
                                            modifier = Modifier.fillMaxWidth().height(4.dp),
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = Color.White.copy(alpha = 0.2f)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${formatSize(task.downloadedBytes)} / ${if (task.totalBytes > 0) formatSize(task.totalBytes) else "Unknown"}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White.copy(alpha = 0.6f)
                                            )
                                            Text(
                                                text = task.speed,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    IconButton(
                                        onClick = {
                                            if (task.status == DownloadStatus.DOWNLOADING) {
                                                AppDownloadManager.pauseDownload(context, task.id)
                                            } else {
                                                AppDownloadManager.resumeDownload(context, task.id)
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (task.status == DownloadStatus.DOWNLOADING) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = "Play/Pause",
                                            tint = Color.White
                                        )
                                    }
                                    IconButton(
                                        onClick = { AppDownloadManager.cancelDownload(context, task.id) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Cancel",
                                            tint = Color.Red.copy(alpha = 0.8f)
                                        )
                                    }
                                }
                            }
                        }

                        if (completedList.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Downloaded Movies (${completedList.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 18.dp, bottom = 12.dp)
                                )
                            }
                            items(completedList, key = { it.id }) { task ->
                                val isApk = task.fileName.endsWith(".apk", ignoreCase = true)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp)
                                        .background(Color(0xFF1E1E1E), RoundedCornerShape(12.dp))
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isApk) Icons.Default.Android else Icons.Default.PlayArrow,
                                        contentDescription = "Completed",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = task.fileName,
                                            color = Color.White,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = formatSize(task.downloadedBytes),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.6f)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    IconButton(
                                        onClick = {
                                            if (isApk) {
                                                AppDownloadManager.installApk(context, task)
                                            } else {
                                                AppDownloadManager.playDownloadedVideo(context, task)
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (isApk) Icons.Default.Android else Icons.Default.PlayArrow,
                                            contentDescription = if (isApk) "Install APK" else "Play Video",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = { AppDownloadManager.deleteDownload(context, task.id) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete",
                                            tint = Color.Red.copy(alpha = 0.8f)
                                        )
                                    }
                                }
                            }
                        }

                        if (activeList.isEmpty() && completedList.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 120.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            imageVector = Icons.Default.Download,
                                            contentDescription = "No Downloads",
                                            tint = Color.White.copy(alpha = 0.3f),
                                            modifier = Modifier.size(72.dp)
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Text(
                                            text = "No Downloads Yet",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White.copy(alpha = 0.8f)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Click download links on movie pages to save movies offline!",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White.copy(alpha = 0.5f),
                                            modifier = Modifier.padding(horizontal = 24.dp),
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Manual Download / Link Inserter Dialog
        if (showManualDownloadDialog) {
            AlertDialog(
                onDismissRequest = { showManualDownloadDialog = false },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Manual Download",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "Download Video/Movie", fontWeight = FontWeight.Bold)
                    }
                },
                text = {
                    Column {
                        if (detectedVideoUrl.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Movie,
                                        contentDescription = "Detected",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Active movie stream detected! Ready to download.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Paste a direct download link or video URL (.mp4, .mkv, .m3u8, etc.):",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        OutlinedTextField(
                            value = manualDownloadUrl,
                            onValueChange = { manualDownloadUrl = it },
                            placeholder = { Text("https://example.com/video.mp4") },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                                focusedLabelColor = MaterialTheme.colorScheme.primary,
                                cursorColor = MaterialTheme.colorScheme.primary
                            ),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Save as File Name:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        OutlinedTextField(
                            value = manualFileName,
                            onValueChange = { manualFileName = it },
                            placeholder = { Text("my_movie.mp4") },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                                focusedLabelColor = MaterialTheme.colorScheme.primary,
                                cursorColor = MaterialTheme.colorScheme.primary
                            ),
                            singleLine = true
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (manualDownloadUrl.isNotBlank()) {
                                showManualDownloadDialog = false
                                AppDownloadManager.startDownload(
                                    context = context,
                                    url = manualDownloadUrl.trim(),
                                    userAgent = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36",
                                    contentDisposition = null,
                                    mimetype = null,
                                    customFileName = manualFileName
                                )
                            } else {
                                android.widget.Toast.makeText(context, "URL cannot be empty!", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("Start Download", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showManualDownloadDialog = false }
                    ) {
                        Text("Cancel", color = MaterialTheme.colorScheme.primary)
                    }
                },
                containerColor = Color(0xFF1E1E1E),
                titleContentColor = Color.White,
                textContentColor = Color.White
            )
        }

        if (showApkDownloadDialog) {
            AlertDialog(
                onDismissRequest = { showApkDownloadDialog = false },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Android,
                            contentDescription = "Download APK",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "App Download / Update", fontWeight = FontWeight.Bold)
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Aap is app ka latest official APK directly download aur update kar sakte hain.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        Text(
                            text = "In-App Downloader se high speed download karein ya browser ke jariye download page open karein.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                    }
                },
                confirmButton = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Button(
                            onClick = {
                                showApkDownloadDialog = false
                                AppDownloadManager.startDownload(
                                    context = context,
                                    url = APK_DOWNLOAD_URL,
                                    customFileName = "Taja_Streamer_Latest.apk"
                                )
                                showDownloadsSheet = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = "Download inside App",
                                tint = Color.Black,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Download Inside App (Fast)", color = Color.Black, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = {
                                showApkDownloadDialog = false
                                try {
                                    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(APK_PAGE_URL))
                                    intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    android.widget.Toast.makeText(context, "Cannot open page: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Launch,
                                contentDescription = "Open in Browser",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open Download Page", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showApkDownloadDialog = false }
                    ) {
                        Text("Cancel", color = MaterialTheme.colorScheme.primary)
                    }
                },
                containerColor = Color(0xFF1E1E1E),
                titleContentColor = Color.White,
                textContentColor = Color.White
            )
        }

        if (showServerSelectorDialog) {
            AlertDialog(
                onDismissRequest = { showServerSelectorDialog = false },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Dns,
                            contentDescription = "Switch Server",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "Select Server / Proxy", fontWeight = FontWeight.Bold)
                    }
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Agar stream load nahi ho rahi ya black screen dikh rahi hai, toh iska matlab aapka ISP (Jio/Airtel/etc.) website ko block kar raha hai. Niche diye proxy servers me se switch karke try karein:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                        
                        serverList.forEachIndexed { index, server ->
                            val isSelected = currentBaseUrl == server
                            Card(
                                onClick = {
                                    showServerSelectorDialog = false
                                    hasError = false
                                    isLoading = true
                                    currentBaseUrl = server
                                },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else Color(0xFF2A2A2A)
                                ),
                                border = if (isSelected) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Server ${index + 1}${if (index == 0) " (Primary)" else ""}",
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White
                                        )
                                        Text(
                                            text = server,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.6f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = { showServerSelectorDialog = false }
                    ) {
                        Text("Cancel", color = MaterialTheme.colorScheme.primary)
                    }
                },
                containerColor = Color(0xFF1E1E1E),
                titleContentColor = Color.White,
                textContentColor = Color.White
            )
        }
    }
}

private fun formatSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
    return String.format("%.1f %s", bytes / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
}
