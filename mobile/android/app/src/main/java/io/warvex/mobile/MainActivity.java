package io.warvex.mobile;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.net.wifi.WifiManager;
import android.view.Gravity;
import android.view.View;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.LinkedHashSet;
import java.util.Set;

public final class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView status;
    private LinearLayout root;
    private WebView webView;
    private boolean pageLoaded;
    private boolean hosting;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(10,18,38));
        getWindow().setNavigationBarColor(Color.rgb(10,18,38));
        showLoadingScreen();
        startLocalGame(true);
        if (Build.VERSION.SDK_INT >= 33
            && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},42);
        }
    }

    private void showLoadingScreen() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(28,32,28,32);
        root.setBackgroundColor(Color.rgb(10,18,38));
        TextView title = new TextView(this);
        title.setText("WARVEX");
        title.setTextColor(Color.WHITE);
        title.setTextSize(30);
        title.setGravity(Gravity.CENTER);
        root.addView(title, new LinearLayout.LayoutParams(-1,-2));
        TextView subtitle = new TextView(this);
        subtitle.setText("Original OpenFront game  •  Local Wi-Fi multiplayer");
        subtitle.setTextColor(Color.LTGRAY);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0,10,0,24);
        root.addView(subtitle);
        addButton("HOST A GAME", v -> startLocalGame(true));
        addButton("JOIN A GAME ON WI-FI", v -> discoverGames());
        status = new TextView(this);
        status.setTextColor(Color.LTGRAY);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0,22,0,0);
        root.addView(status,new LinearLayout.LayoutParams(-1,-2));
        setContentView(root);
    }

    private void addButton(String label, View.OnClickListener action) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(34,75,130)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,-2);
        lp.setMargins(0,8,0,8);
        root.addView(b,lp);
        b.setOnClickListener(action);
    }

    private void startLocalGame(boolean host) {
        hosting = host;
        pageLoaded = false;
        status.setText("Starting your local game host…");
        Intent service = new Intent(this,HostService.class);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(service); else startService(service);
        handler.postDelayed(this::checkHost,500);
    }

    private void checkHost() {
        if (isFinishing() || pageLoaded) return;
        new Thread(() -> {
            boolean ready=false;
            HttpURLConnection c=null;
            try {
                c=(HttpURLConnection)new URL("http://127.0.0.1:9000/api/lan/health").openConnection();
                c.setConnectTimeout(1000); c.setReadTimeout(1000);
                ready=c.getResponseCode()==200;
            } catch(Exception ignored) {} finally { if(c!=null)c.disconnect(); }
            final boolean ok=ready;
            runOnUiThread(() -> {
                if(ok && !pageLoaded) openGame("http://127.0.0.1:9000/");
                else if(!pageLoaded) {
                    status.setText("Preparing WARVEX…");
                    handler.postDelayed(this::checkHost,1200);
                }
            });
        },"warvex-host-probe").start();
    }

    private void discoverGames() {
        status.setText("Searching for a WARVEX host on this Wi-Fi / hotspot…");
        new Thread(() -> {
            Set<String> found=new LinkedHashSet<>();
            WifiManager.MulticastLock lock=null;
            try {
                WifiManager wifi=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);
                if(wifi!=null) {
                    lock=wifi.createMulticastLock("warvex-discovery");
                    lock.setReferenceCounted(false);
                    lock.acquire();
                }
                try(DatagramSocket socket=new DatagramSocket(null)) {
                    socket.setReuseAddress(true);
                    socket.bind(new InetSocketAddress(0));
                    socket.setBroadcast(true);
                    socket.setSoTimeout(500);
                    byte[] request="WARVEX_DISCOVER_V1".getBytes("UTF-8");
                    DatagramPacket packet=new DatagramPacket(request,request.length,
                        InetAddress.getByName("255.255.255.255"),9001);
                    socket.send(packet);
                    long until=System.currentTimeMillis()+4500;
                    byte[] buf=new byte[512];
                    while(System.currentTimeMillis()<until) {
                        try {
                            DatagramPacket reply=new DatagramPacket(buf,buf.length);
                            socket.receive(reply);
                            String msg=new String(reply.getData(),reply.getOffset(),reply.getLength(),"UTF-8");
                            if(msg.startsWith("WARVEX|")) found.add("http://"+reply.getAddress().getHostAddress()+":9000");
                        } catch(java.net.SocketTimeoutException ignored) {}
                    }
                }
            } catch(Exception e) {
                android.util.Log.w("WARVEX","LAN discovery failed",e);
            } finally {
                if(lock!=null && lock.isHeld()) lock.release();
            }
            runOnUiThread(() -> {
                if(found.isEmpty()) status.setText("No host found. Ask the host to open WARVEX → HOST A GAME, then connect both phones to the same Wi-Fi or hotspot.");
                else {
                    status.setText("Found "+found.size()+" host(s). Tap to join:");
                    for(String url:found) addButton("JOIN WARVEX  •  "+url.substring(7), v -> openGame(url+"/"));
                }
            });
        },"warvex-lan-discovery").start();
    }

    private void openGame(String url) {
        pageLoaded=true;
        webView=new WebView(this);
        webView.setBackgroundColor(Color.rgb(10,18,38));
        WebSettings s=webView.getSettings();
        s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setDatabaseEnabled(true);
        s.setLoadsImagesAutomatically(true); s.setUseWideViewPort(true); s.setLoadWithOverviewMode(true);
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient());
        setContentView(webView);
        webView.loadUrl(url);
    }

    @Override public void onBackPressed() {
        if(webView!=null && webView.canGoBack()) webView.goBack();
        else { finish(); }
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if(webView!=null){webView.stopLoading();webView.destroy();webView=null;}
        super.onDestroy();
    }
}