package io.warvex.mobile;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.NetworkInterface;
import java.util.Enumeration;

public final class HostService extends Service {
    public static final String ACTION_STOP = "io.warvex.mobile.STOP_HOST";
    private static final String CHANNEL_ID = "warvex_lan_host";
    private static final int NOTIFICATION_ID = 42;
    private Thread nodeThread;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            );
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopLocalHost();
            return START_NOT_STICKY;
        }
        if (nodeThread == null || !nodeThread.isAlive()) {
            nodeThread = new Thread(() -> {
                try {
                    File root = new File(getFilesDir(), "warvex");
                    copyAssetTree("warvex", root);
                    int result = NativeNode.startNode(
                        root.getAbsolutePath(),
                        getCacheDir().getAbsolutePath()
                    );
                    android.util.Log.i("WARVEX", "Local Node host exited: " + result);
                } catch (Exception error) {
                    android.util.Log.e("WARVEX", "Could not start local host", error);
                }
            }, "warvex-node-host");
            nodeThread.start();
        }
        return START_STICKY;
    }

    private void stopLocalHost() {
        new Thread(() -> {
            try {
                java.net.HttpURLConnection connection =
                    (java.net.HttpURLConnection) new java.net.URL(
                        "http://127.0.0.1:9000/api/lan/shutdown"
                    ).openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(1500);
                connection.setReadTimeout(1500);
                connection.getResponseCode();
                connection.disconnect();
            } catch (Exception ignored) {
                // The host may already have stopped.
            }
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
        }, "warvex-host-stop").start();
    }

    private void copyAssetTree(String assetPath, File destination) throws Exception {
        String[] children = getAssets().list(assetPath);
        if (children != null && children.length > 0) {
            if (!destination.exists() && !destination.mkdirs()) {
                throw new IllegalStateException("Cannot create " + destination);
            }
            for (String child : children) {
                copyAssetTree(assetPath + "/" + child, new File(destination, child));
            }
            return;
        }
        File parent = destination.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IllegalStateException("Cannot create " + parent);
        }
        try (InputStream input = getAssets().open(assetPath);
             FileOutputStream output = new FileOutputStream(destination)) {
            byte[] buffer = new byte[64 * 1024];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationChannel channel = new NotificationChannel(
            CHANNEL_ID,
            "WARVEX local multiplayer",
            NotificationManager.IMPORTANCE_LOW
        );
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    private Notification buildNotification() {
        Intent stopIntent = new Intent(this, HostService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPending = PendingIntent.getService(
            this,
            7,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(this, CHANNEL_ID)
            : new Notification.Builder(this);
        String ip = localAddress();
        String joinText = ip == null
            ? "Connect devices to the same Wi-Fi or hotspot"
            : "Join from another device: http://" + ip + ":9000";
        return builder
            .setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setContentTitle("WARVEX LAN host")
            .setContentText(joinText)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "Stop host", stopPending)
            .build();
    }

    public static String localAddress() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface network = interfaces.nextElement();
                Enumeration<java.net.InetAddress> addresses = network.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    java.net.InetAddress address = addresses.nextElement();
                    if (!address.isLoopbackAddress()
                        && address instanceof Inet4Address
                        && address.isSiteLocalAddress()) {
                        return address.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
