package io.warvex.mobile;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.HttpURLConnection;
import java.net.URL;

public final class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private FrameLayout container;
    private WebView webView;
    private ProgressBar progress;
    private boolean opening;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(12, 18, 28));
        getWindow().setNavigationBarColor(Color.rgb(12, 18, 28));
        showLoading();
        // First device becomes the host. Other devices on the same hotspot/Wi-Fi
        // discover that host and load the exact same original OpenFront page.
        discoverHostThenStartOrJoin();
        if (Build.VERSION.SDK_INT >= 33
            && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 42);
        }
    }

    private void showLoading() {
        container = new FrameLayout(this);
        container.setBackgroundColor(Color.rgb(12, 18, 28));
        progress = new ProgressBar(this);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        );
        container.addView(progress, lp);
        setContentView(container);
    }

    private void discoverHostThenStartOrJoin() {
        new Thread(() -> {
            String hostUrl = findHost();
            runOnUiThread(() -> {
                if (isFinishing() || opening) return;
                if (hostUrl != null) {
                    openGame(hostUrl + "/");
                } else {
                    startLocalHost();
                }
            });
        }, "warvex-auto-discovery").start();
    }

    private String findHost() {
        WifiManager.MulticastLock lock = null;
        try {
            WifiManager wifi = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
            if (wifi != null) {
                lock = wifi.createMulticastLock("warvex-discovery");
                lock.setReferenceCounted(false);
                lock.acquire();
            }
            try (DatagramSocket socket = new DatagramSocket(null)) {
                socket.setReuseAddress(true);
                socket.bind(new InetSocketAddress(0));
                socket.setBroadcast(true);
                socket.setSoTimeout(450);
                byte[] request = "WARVEX_DISCOVER_V1".getBytes("UTF-8");
                DatagramPacket packet = new DatagramPacket(
                    request, request.length, InetAddress.getByName("255.255.255.255"), 9001
                );
                socket.send(packet);
                long deadline = System.currentTimeMillis() + 2200;
                byte[] buffer = new byte[512];
                while (System.currentTimeMillis() < deadline) {
                    try {
                        DatagramPacket reply = new DatagramPacket(buffer, buffer.length);
                        socket.receive(reply);
                        String message = new String(
                            reply.getData(), reply.getOffset(), reply.getLength(), "UTF-8"
                        );
                        if (message.startsWith("WARVEX|")) {
                            String candidate = "http://" + reply.getAddress().getHostAddress() + ":9000";
                            if (isHostReady(candidate)) return candidate;
                        }
                    } catch (java.net.SocketTimeoutException ignored) { }
                }
            }
        } catch (Exception error) {
            android.util.Log.w("WARVEX", "Host discovery failed; starting local host", error);
        } finally {
            if (lock != null && lock.isHeld()) lock.release();
        }
        return null;
    }

    private boolean isHostReady(String baseUrl) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(baseUrl + "/api/lan/health").openConnection();
            connection.setConnectTimeout(700);
            connection.setReadTimeout(700);
            return connection.getResponseCode() == 200;
        } catch (Exception ignored) {
            return false;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private void startLocalHost() {
        Intent service = new Intent(this, HostService.class);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(service);
        else startService(service);
        waitForLocalHost();
    }

    private void waitForLocalHost() {
        if (isFinishing() || opening) return;
        new Thread(() -> {
            boolean ready = isHostReady("http://127.0.0.1:9000");
            runOnUiThread(() -> {
                if (isFinishing() || opening) return;
                if (ready) openGame("http://127.0.0.1:9000/");
                else handler.postDelayed(this::waitForLocalHost, 800);
            });
        }, "warvex-host-probe").start();
    }

    private void openGame(String url) {
        if (opening || isFinishing()) return;
        opening = true;
        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setLoadsImagesAutomatically(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        webView.setBackgroundColor(Color.rgb(12, 18, 28));
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient());
        container.addView(webView, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ));
        progress.setVisibility(View.VISIBLE);
        webView.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView view, String finishedUrl) {
                progress.setVisibility(View.GONE);
            }
        });
        webView.loadUrl(url);
    }

    @Override public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
