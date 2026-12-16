package com.veradroid.clarapanel;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.os.IBinder;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

// Passive top-right battery indicator for e-ink reading.
// Redraws only when integer percentage or charging state changes; 100% touch pass-through.
public final class BatteryHud extends Service {
    private static volatile HudView activeView;
    private static volatile boolean panelOpen;

    private WindowManager wm;
    private HudView view;
    private boolean receiverRegistered;

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context ctx, Intent intent) {
            if (view != null && intent != null) view.updateFromIntent(intent);
        }
    };

    public static void setPanelVisible(boolean open) {
        panelOpen = open;
        final HudView v = activeView;
        if (v != null) {
            v.post(new Runnable() {
                @Override public void run() {
                    v.setVisibility(panelOpen ? View.GONE : View.VISIBLE);
                }
            });
        }
    }

    @Override public IBinder onBind(Intent intent) {
        return null;
    }

    @Override public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (wm == null) return;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float unit = Math.max(1f, Math.min(dm.widthPixels, dm.heightPixels) / 560f);
        view = new HudView(this, unit);
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                Math.round(54 * unit),
                Math.round(18 * unit),
                WindowManager.LayoutParams.TYPE_SYSTEM_OVERLAY,
                flags,
                PixelFormat.OPAQUE);
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.x = Math.round(6 * unit);
        lp.y = Math.round(3 * unit);
        if (!attach(lp)) {
            lp.type = WindowManager.LayoutParams.TYPE_TOAST;
            if (!attach(lp)) {
                view = null;
                stopSelf();
                return;
            }
        }
        activeView = view;
        if (panelOpen) view.setVisibility(View.GONE);
        Intent sticky = registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        receiverRegistered = true;
        if (sticky != null) view.updateFromIntent(sticky);
    }

    private boolean attach(WindowManager.LayoutParams lp) {
        try {
            wm.addView(view, lp);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (view != null) {
            Intent sticky = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (sticky != null) view.updateFromIntent(sticky);
            view.setVisibility(panelOpen ? View.GONE : View.VISIBLE);
        }
        return START_STICKY;
    }

    @Override public void onDestroy() {
        if (receiverRegistered) {
            try { unregisterReceiver(batteryReceiver); } catch (Throwable ignored) {}
            receiverRegistered = false;
        }
        if (activeView == view) activeView = null;
        if (wm != null && view != null) {
            try { wm.removeView(view); } catch (Throwable ignored) {}
            view = null;
        }
        super.onDestroy();
    }

    static final class HudView extends View {
        private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float unit;
        private int pct = -1;
        private boolean charging;

        HudView(Context ctx, float unit) {
            super(ctx);
            this.unit = unit;
        }

        void updateFromIntent(Intent intent) {
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (level < 0 || scale <= 0) return;
            int nextPct = Math.max(0, Math.min(100, (level * 100 + scale / 2) / scale));
            int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            boolean nextCharging = status == BatteryManager.BATTERY_STATUS_CHARGING
                    || status == BatteryManager.BATTERY_STATUS_FULL;
            if (nextPct != pct || nextCharging != charging) {
                pct = nextPct;
                charging = nextCharging;
                invalidate();
            }
        }

        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            c.drawColor(Color.WHITE);
            if (pct < 0 || unit <= 0) return;
            c.save();
            c.scale(unit, unit);
            pen.setColor(Color.BLACK);
            pen.setStyle(Paint.Style.FILL);
            pen.setTypeface(Typeface.DEFAULT_BOLD);
            pen.setTextSize(10.5f);
            pen.setTextAlign(Paint.Align.RIGHT);
            String label = (charging ? "+" : "") + pct + "%";
            float cy = 9f;
            c.drawText(label, 33f, cy - (pen.ascent() + pen.descent()) / 2f, pen);
            pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeWidth(1.1f);
            c.drawRect(36f, 4.5f, 50f, 13.5f, pen);
            pen.setStyle(Paint.Style.FILL);
            float fillW = Math.max(0f, Math.min(10f, pct * 0.10f));
            if (fillW > 0f) c.drawRect(38f, 6.5f, 38f + fillW, 11.5f, pen);
            c.drawRect(50.5f, 7f, 52f, 11f, pen);
            c.restore();
        }
    }
}
