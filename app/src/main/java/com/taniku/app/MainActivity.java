package com.taniku.app;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.Insets;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.print.PrintManager;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.JavascriptInterface;
import android.webkit.JsResult;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.webkit.WebViewAssetLoader;

import org.json.JSONObject;

public class MainActivity extends ComponentActivity {

    // Halaman utama dimuat dari website agar fetch() berjalan same-origin.
    // InfinityFree memblokir AJAX lintas domain dari aplikasi native.
    private static final String APP_URL =
            "https://taniku.infinityfree.me/";
    private static final String LOCAL_URL =
            "https://appassets.androidplatform.net/assets/index.html";
    private static final String APP_HOST = "appassets.androidplatform.net";
    private static final String REMOTE_HOST = "taniku.infinityfree.me";
    private static final int GREEN_DARK = Color.parseColor("#1b5e20");
    private static final int DARK_BG = Color.parseColor("#121814");
    private static final String PREFS_NAME = "taniku_prefs";
    private static final String PREF_DARK = "dark_mode";
    private static final String PREF_VERSION_CODE = "version_code";

    private WebView webView;
    private LinearLayout rootLayout;
    private View statusSpacer;
    private View navSpacer;

    private boolean hasNetwork() {
        ConnectivityManager manager =
                (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (manager == null) {
            return false;
        }
        Network network = manager.getActiveNetwork();
        if (network == null) {
            return false;
        }
        NetworkCapabilities caps = manager.getNetworkCapabilities(network);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    @SuppressLint("SetJavaScriptEnabled")
    @SuppressWarnings("deprecation") // branch kompatibilitas untuk API < 30
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Tema harus dipilih sebelum super.onCreate agar jendela awal tidak
        // sempat putih saat mode gelap.
        boolean darkStarting =
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                        .getBoolean(PREF_DARK, false);
        setTheme(darkStarting ? R.style.AppTheme_Dark : R.style.AppTheme);
        super.onCreate(savedInstanceState);

        Window window = getWindow();
        setupEdgeToEdge(window);

        int startBackground = darkStarting ? DARK_BG : Color.WHITE;
        window.setBackgroundDrawable(new ColorDrawable(startBackground));

        LinearLayout root = new LinearLayout(this);
        rootLayout = root;
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(startBackground);

        statusSpacer = new View(this);
        statusSpacer.setBackgroundColor(darkStarting ? DARK_BG : GREEN_DARK);
        root.addView(statusSpacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0));

        webView = new WebView(this);
        webView.setBackgroundColor(startBackground);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        // Izinkan pinch-to-zoom agar pengguna yang butuh teks lebih besar
        // tetap bisa membaca; kontrol zoom bawaan disembunyikan.
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setSupportMultipleWindows(false);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        // Selalu ambil versi terbaru; fallback lokal tetap ada lewat onReceivedError.
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);

        final WebViewAssetLoader assetLoader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        // Kirim penanda dan versi aplikasi ke halaman agar menu bisa
        // mengecek update dan menyembunyikan tombol unduh APK.
        final String appUrl = Uri.parse(APP_URL)
                .buildUpon()
                .appendQueryParameter("app", "1")
                .appendQueryParameter("v", String.valueOf(BuildConfig.VERSION_CODE))
                .appendQueryParameter("vn", BuildConfig.VERSION_NAME)
                // cache-busting tiap kali dibuka agar konten terbaru selalu dimuat
                .appendQueryParameter("_t", String.valueOf(System.currentTimeMillis()))
                .build()
                .toString();
        final String localFallback = Uri.parse(LOCAL_URL)
                .buildUpon()
                .appendQueryParameter("site", appUrl)
                .appendQueryParameter("v", String.valueOf(BuildConfig.VERSION_CODE))
                .appendQueryParameter("vn", BuildConfig.VERSION_NAME)
                .build()
                .toString();

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(
                    WebView view, WebResourceRequest request) {
                return assetLoader.shouldInterceptRequest(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                String host = url.getHost();
                String path = url.getPath();
                boolean localAsset = APP_HOST.equals(host)
                        && path != null
                        && path.startsWith("/assets/");
                boolean site = REMOTE_HOST.equals(host);
                return !localAsset && !site;
            }

            @Override
            public void onReceivedError(
                    WebView view, WebResourceRequest request, WebResourceError error) {
                if (!request.isForMainFrame()) {
                    return;
                }
                loadLocalFallbackIfNeeded(view);
            }

            @Override
            public void onReceivedHttpError(
                    WebView view, WebResourceRequest request,
                    WebResourceResponse errorResponse) {
                if (!request.isForMainFrame()) {
                    return;
                }
                // Server sedang bermasalah (mis. 502 dari hosting gratis):
                // tetap tampilkan aplikasi dari aset lokal agar bisa dipakai.
                if (errorResponse.getStatusCode() >= 500) {
                    loadLocalFallbackIfNeeded(view);
                }
            }

            private void loadLocalFallbackIfNeeded(WebView view) {
                String current = view.getUrl();
                if (current != null && current.startsWith(LOCAL_URL)) {
                    return;
                }
                view.loadUrl(localFallback);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                view.evaluateJavascript(
                        "(function(){try{if(window.__tanikuHooked)return;"
                                + "window.__tanikuHooked=true;"
                                + "window.print=function(){TanikuAndroid.printPage();};"
                                + "}catch(e){}})();",
                        null);
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onJsAlert(WebView view, String url, String message,
                                     final JsResult result) {
                new AlertDialog.Builder(MainActivity.this)
                        .setMessage(message)
                        .setPositiveButton(android.R.string.ok,
                                (dialog, which) -> result.confirm())
                        .setOnCancelListener(dialog -> result.cancel())
                        .show();
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView view, String url, String message,
                                       final JsResult result) {
                new AlertDialog.Builder(MainActivity.this)
                        .setMessage(message)
                        .setPositiveButton(android.R.string.ok,
                                (dialog, which) -> result.confirm())
                        .setNegativeButton(android.R.string.cancel,
                                (dialog, which) -> result.cancel())
                        .setOnCancelListener(dialog -> result.cancel())
                        .show();
                return true;
            }
        });

        webView.addJavascriptInterface(new PrintBridge(), "TanikuAndroid");
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);

        LinearLayout.LayoutParams webParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(webView, webParams);

        navSpacer = new View(this);
        navSpacer.setBackgroundColor(
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ? Color.WHITE : GREEN_DARK);
        root.addView(navSpacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0));

        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int top;
            int bottom;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                // Spacer bawah hanya dipakai saat keyboard muncul. Saat normal,
                // WebView menggambar sampai bawah dan CSS memakai safe-area.
                bottom = insets.getInsets(WindowInsets.Type.ime()).bottom;
                top = bars.top;
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
            }
            setHeight(statusSpacer, top);
            setHeight(navSpacer, bottom);
            return insets;
        });

        setContentView(root);
        root.requestApplyInsets();

        // Hapus cache WebView saat versi aplikasi berubah agar tidak
        // menampilkan versi lama setelah update APK.
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        int savedVersion = prefs.getInt(PREF_VERSION_CODE, 0);
        int currentVersion = BuildConfig.VERSION_CODE;
        if (savedVersion != currentVersion) {
            webView.clearCache(true);
            webView.clearFormData();
            prefs.edit().putInt(PREF_VERSION_CODE, currentVersion).apply();
            // Lepaskan service worker + hapus caches agar versi lama tidak tersaji.
            webView.evaluateJavascript(
                    "(async()=>{try{"
                            + "if('serviceWorker' in navigator){"
                            + "const regs=await navigator.serviceWorker.getRegistrations();"
                            + "await Promise.all(regs.map(r=>r.unregister()));}"
                            + "if('caches' in window){const ks=await caches.keys();"
                            + "await Promise.all(ks.map(k=>caches.delete(k)));}"
                            + "}catch(e){}})();",
                    null);
        }

        // Selalu bersihkan cache + lepaskan service worker agar konten terbaru.
        webView.clearCache(true);
        webView.evaluateJavascript(
                "(async()=>{try{if('serviceWorker' in navigator){"
                        + "const regs=await navigator.serviceWorker.getRegistrations();"
                        + "await Promise.all(regs.map(r=>r.unregister()));}"
                        + "if('caches' in window){const ks=await caches.keys();"
                        + "await Promise.all(ks.map(k=>caches.delete(k)));}"
                        + "}catch(e){}})();",
                null);

        webView.loadUrl(hasNetwork() ? appUrl : localFallback);

        String debugEmail = BuildConfig.DEBUG ? getIntent().getStringExtra("debug_email") : null;
        String debugPassword = BuildConfig.DEBUG ? getIntent().getStringExtra("debug_password") : null;
        if (BuildConfig.DEBUG && debugEmail != null && debugPassword != null) {
            String js = "if (typeof openAuthModal === 'function') openAuthModal();"
                    + "setTimeout(function(){"
                    + "var e = document.getElementById('authEmail');"
                    + "var p = document.getElementById('authPassword');"
                    + "if (e) e.value = " + JSONObject.quote(debugEmail) + ";"
                    + "if (p) p.value = " + JSONObject.quote(debugPassword) + ";"
                    + "if (typeof submitAuth === 'function') submitAuth();"
                    + "}, 1200);";
            webView.postDelayed(() -> {
                if (webView != null) webView.evaluateJavascript(js, null);
            }, 2500);
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (webView != null && webView.canGoBack()) {
                    webView.goBack();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    private static void setHeight(View view, int height) {
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params.height != height) {
            params.height = height;
            view.setLayoutParams(params);
        }
    }

    @SuppressWarnings("deprecation") // branch kompatibilitas untuk API < 30
    private void setupEdgeToEdge(Window window) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false);
            window.setStatusBarColor(Color.TRANSPARENT);
            window.setNavigationBarColor(Color.TRANSPARENT);
            WindowInsetsController controller = window.getDecorView().getWindowInsetsController();
            if (controller != null) {
                int lightNav = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                int lightStatus = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS;
                controller.setSystemBarsAppearance(
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ? lightNav : 0, lightNav);
                controller.setSystemBarsAppearance(0, lightStatus);
            }
        } else {
            int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            window.getDecorView().setSystemUiVisibility(flags);
            window.setStatusBarColor(Color.TRANSPARENT);
            window.setNavigationBarColor(Color.TRANSPARENT);
        }
    }

    public class PrintBridge {
        @JavascriptInterface
        public void saveState(String key, String value) {
            try {
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                        .edit().putString("web_" + key, value).apply();
            } catch (Exception ignored) {}
        }

        @JavascriptInterface
        public String loadState(String key) {
            try {
                return getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                        .getString("web_" + key, null);
            } catch (Exception e) {
                return null;
            }
        }

        @JavascriptInterface
        public void removeState(String key) {
            try {
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                        .edit().remove("web_" + key).apply();
            } catch (Exception ignored) {}
        }

        @JavascriptInterface
        public void printPage() {
            runOnUiThread(() -> {
                if (webView == null) {
                    return;
                }
                PrintManager manager = (PrintManager) getSystemService(PRINT_SERVICE);
                if (manager != null) {
                    String job = getString(R.string.app_name) + " - Laporan";
                    manager.print(job, webView.createPrintDocumentAdapter(job), null);
                }
            });
        }

        @JavascriptInterface
        public void openUrl(String url) {
            runOnUiThread(() -> {
                try {
                    Uri u = Uri.parse(url);
                    String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase();
                    // Hanya izinkan http/https agar tidak buka intent berbahaya.
                    if (!scheme.equals("http") && !scheme.equals("https")) return;
                    Intent intent = new Intent(Intent.ACTION_VIEW, u);
                    startActivity(intent);
                } catch (Exception ignored) {
                    // Tidak ada aplikasi yang bisa membuka tautan.
                }
            });
        }

        @JavascriptInterface
        public void setDarkMode(boolean dark) {
            runOnUiThread(() -> {
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                        .edit()
                        .putBoolean(PREF_DARK, dark)
                        .apply();
                int background = dark ? DARK_BG : Color.WHITE;
                getWindow().setBackgroundDrawable(new ColorDrawable(background));
                if (rootLayout != null) rootLayout.setBackgroundColor(background);
                if (webView != null) webView.setBackgroundColor(background);
                if (navSpacer != null) navSpacer.setBackgroundColor(background);
                if (statusSpacer != null) {
                    statusSpacer.setBackgroundColor(dark ? DARK_BG : GREEN_DARK);
                }
            });
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
