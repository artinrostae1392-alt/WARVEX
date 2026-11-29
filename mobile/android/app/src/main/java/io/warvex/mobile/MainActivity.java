package io.warvex.mobile;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.TextView;

import java.net.HttpURLConnection;
import java.net.URL;

public final class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView status;
    private WebView webView;
    private boolean pageLoaded;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.rgb(10, 18, 38));
        getWindow().setNavigationBarColor(Color.rgb(10, 18, 38));
        status = new TextView(this);
        status.setTextColor(Color.WHITE);
        status.setTextSize(17);
        status.setBackgroundColor(Color.rgb(10, 18, 38));
        status.setGravity(android.view.Gravity.CENTER);
        status.setText("Starting WARVEX local host…\n\nKeep this app open while hosting.");
        setContentView(status);

        if (Build.VERSION.SDK_INT >= 33
            && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                new String[] { android.Manifest.permission.POST_NOTIFICATIONS },
                42
            );
        }

        Intent service = new Intent(this, HostService.class);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(service);
        else startService(service);
        handler.postDelayed(this::checkHost, 1000);
    }

    private void checkHost() {
        if (isFinishing() || pageLoaded) return;
        new Thread(() -> {
            boolean ready = false;
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(
                    "http://127.0.0.1:9000/api/lan/health"
                ).openConnection();
                connection.setConnectTimeout(1000);
                connection.setReadTimeout(1000);
                ready = connection.getResponseCode() == 200;
            } catch (Exception ignored) {
            } finally {
                if (connection != null) connection.disconnect();
            }
            final boolean isReady = ready;
            runOnUiThread(() -> {
                if (isReady && !pageLoaded) showGame();
                else if (!pageLoaded) {
                    String ip = HostService.localAddress();
                    status.setText(
                        "Starting WARVEX…\n\n"
                        + (ip == null ? "Connect to Wi-Fi or a hotspot" :
                           "Other devices: http://" + ip + ":9000")
                    );
                    handler.postDelayed(this::checkHost, 1500);
                }
            });
        }, "warvex-host-probe").start();
    }

    private void showGame() {
        pageLoaded = true;
        webView = new WebView(this);
        webView.setBackgroundColor(Color.rgb(10, 18, 38));
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setLoadsImagesAutomatically(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        // The JavaScript bridge exposes the host LAN address. Keep it
        // available only to the trusted loopback-served game shell.
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(
                WebView view,
                WebResourceRequest request
            ) {
                String scheme = request.getUrl().getScheme();
                String host = request.getUrl().getHost();
                return !("http".equals(scheme)
                    && ("127.0.0.1".equals(host) || "localhost".equals(host)));
            }
        });
        webView.setWebChromeClient(new WebChromeClient());
        webView.addJavascriptInterface(new LanHostBridge(), "WarvexAndroid");
        setContentView(webView);
        webView.loadUrl("http://127.0.0.1:9000/");
    }

    /** Exposes only the host's local HTTP origin to the trusted local WebView. */
    public static final class LanHostBridge {
        @JavascriptInterface
        public String getLanBaseUrl() {
            String ip = HostService.localAddress();
            return ip == null ? "" : "http://" + ip + ":9000";
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
