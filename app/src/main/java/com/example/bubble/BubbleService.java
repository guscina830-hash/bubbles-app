package com.example.bubble;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.FrameLayout;

public class BubbleService extends Service {

    private WindowManager wm;
    private DragLayout root;
    private WindowManager.LayoutParams lp;
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        startAsForeground();
        createBubble();
    }

    private void startAsForeground() {
        String channelId = "bubble_channel";
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(
                    channelId, "Bubble", NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE))
                    .createNotificationChannel(ch);
        }
        Notification.Builder nb = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, channelId)
                : new Notification.Builder(this);
        Notification n = nb.setContentTitle("Neon Bubble aktif")
                .setContentText("Bubble sedang mengambang")
                .setSmallIcon(R.drawable.ic_notif)
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, 0x40000000); // FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            startForeground(1, n);
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private void createBubble() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);

        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        lp = new WindowManager.LayoutParams(
                dp(76), dp(76), type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = dp(12);
        lp.y = dp(220);

        root = new DragLayout(this);

        WebView web = new WebView(this);
        web.setBackgroundColor(Color.TRANSPARENT);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        web.addJavascriptInterface(new Bridge(), "Android");
        web.loadUrl("file:///android_asset/bubble.html");

        root.addView(web, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        wm.addView(root, lp);
    }

    // Jembatan JS -> Java, dipanggil di JS lewat Android.namaFungsi()
    private class Bridge {
        @JavascriptInterface
        public void resize(final int wDp, final int hDp) {
            main.post(new Runnable() {
                @Override
                public void run() {
                    if (root == null) return;
                    lp.width = dp(wDp);
                    lp.height = dp(hDp);
                    // jaga supaya panel tidak keluar layar
                    DisplayMetrics dm = getResources().getDisplayMetrics();
                    lp.x = Math.max(0, Math.min(lp.x, dm.widthPixels - lp.width));
                    lp.y = Math.max(0, Math.min(lp.y, dm.heightPixels - lp.height));
                    wm.updateViewLayout(root, lp);
                }
            });
        }

        @JavascriptInterface
        public void close() {
            main.post(new Runnable() {
                @Override
                public void run() {
                    stopSelf();
                }
            });
        }

        @JavascriptInterface
        public void openApp() {
            Intent i = new Intent(BubbleService.this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        }
    }

    // Bisa digeser, tapi klik tetap diteruskan ke WebView
    private class DragLayout extends FrameLayout {
        private float downX, downY;
        private int startX, startY;
        private boolean dragging;
        private final int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();

        DragLayout(Context c) {
            super(c);
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent ev) {
            switch (ev.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    downX = ev.getRawX();
                    downY = ev.getRawY();
                    startX = lp.x;
                    startY = lp.y;
                    dragging = false;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (Math.abs(ev.getRawX() - downX) > slop
                            || Math.abs(ev.getRawY() - downY) > slop) {
                        dragging = true;
                    }
                    break;
            }
            return dragging;
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            switch (ev.getAction()) {
                case MotionEvent.ACTION_MOVE:
                    lp.x = startX + (int) (ev.getRawX() - downX);
                    lp.y = startY + (int) (ev.getRawY() - downY);
                    wm.updateViewLayout(this, lp);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    return true;
            }
            return true;
        }
    }

    @Override
    public void onDestroy() {
        if (root != null) {
            wm.removeView(root);
            root = null;
        }
        super.onDestroy();
    }
                                    }
