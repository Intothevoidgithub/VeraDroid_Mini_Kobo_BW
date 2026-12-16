package com.veradroid.clarapanel;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.FileObserver;
import android.os.SystemClock;
import android.system.Os;
import android.system.OsConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import java.io.BufferedReader;
import java.io.FileDescriptor;
import java.io.FileReader;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

// One translucent sheet over the existing page. No service, timer or network permission.
public final class QuickPanel extends Activity {
    private static final String DIR = "/dev/kfb/quick";
    private Sheet sheet;
    private FileObserver changes;
    private boolean clockRegistered;
    private final BroadcastReceiver clockTick = new BroadcastReceiver() {
        @Override public void onReceive(Context ctx, Intent intent) {
            if (sheet != null) {
                sheet.refreshClock();
                sheet.invalidate();
            }
        }
    };

    static String now24h() {
        SimpleDateFormat fmt = new SimpleDateFormat("HH:mm", Locale.US);
        fmt.setTimeZone(TimeZone.getDefault());
        return fmt.format(new Date());
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        getWindow().setWindowAnimations(0);
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        sheet = new Sheet();
        setContentView(sheet);
        changes = new FileObserver(DIR, FileObserver.MOVED_TO) {
            @Override public void onEvent(int event, String path) {
                if ("status".equals(path)) sheet.post(sheet.reload);
            }
        };
    }

    @Override protected void onResume() {
        super.onResume();
        BatteryHud.setPanelVisible(true);
        if (!clockRegistered) {
            IntentFilter f = new IntentFilter();
            f.addAction(Intent.ACTION_TIME_TICK);
            f.addAction(Intent.ACTION_TIME_CHANGED);
            f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
            registerReceiver(clockTick, f);
            clockRegistered = true;
        }
        changes.startWatching();
        sheet.refreshClock();
        sheet.reload.run();
    }

    @Override protected void onPause() {
        BatteryHud.setPanelVisible(false);
        if (clockRegistered) {
            unregisterReceiver(clockTick);
            clockRegistered = false;
        }
        changes.stopWatching();
        sheet.removeCallbacks(sheet.reload);
        super.onPause();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        sheet.refreshClock();
        sheet.reload.run();
    }

    @Override public void finish() {
        super.finish();
        overridePendingTransition(0, 0);
    }

    // A short atomic pipe write. Never wait on the UI thread for a host reader.
    private boolean send(String line) {
        FileDescriptor fd = null;
        try {
            fd = Os.open(DIR + "/cmd", OsConstants.O_WRONLY | OsConstants.O_NONBLOCK |
                    OsConstants.O_NOFOLLOW, 0);
            byte[] bytes = (line + "\n").getBytes(StandardCharsets.US_ASCII);
            return Os.write(fd, bytes, 0, bytes.length) == bytes.length;
        } catch (Exception e) {
            sheet.message = "连接中断，请重新下拉";
            sheet.invalidate();
            return false;
        } finally {
            if (fd != null) try { Os.close(fd); } catch (Exception ignored) {}
        }
    }

    final class Sheet extends View {
        private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] level = {0, 0};
        private final int[] maximum = {100, 10};
        private final String[] label = {"亮度", "暖光"};
        private int battery, held = -1, lastSent = -1;
        private boolean wifi, wifiConnected, pending, invert, ready;
        private String message = "";
        private String wifiSsid = "";
        private String clock = now24h();
        private long sentTime;
        private float x0, y0, unit, width;
        private static final int CLOSE=2, WIFI=3, PICKER=4, INVERT=5, EXIT=6, OUTSIDE=7;
        Sheet() {
            super(QuickPanel.this);
            setClickable(true);
            setContentDescription("阅读控制面板");
        }

        void refreshClock() {
            clock = now24h();
        }

        final Runnable reload = new Runnable() {
            @Override public void run() {
                try (BufferedReader r = new BufferedReader(new FileReader(DIR + "/status"))) {
                    String[] values = r.readLine().split(" ");
                    int light = Integer.parseInt(values[0]);
                    int warm = Integer.parseInt(values[1]);
                    if (held != 0) level[0] = light;
                    if (held != 1) level[1] = (warm * 10 + 12) / 24;
                    battery = Integer.parseInt(values[2]);
                    wifi = "1".equals(values[3]);
                    pending = "1".equals(values[4]);
                    message = "error".equals(values[5]) ? "请检查 Wi-Fi 设置" : "";
                    invert = values.length > 6 && "1".equals(values[6]);
                    wifiConnected = wifi && values.length > 7 && "1".equals(values[7]);
                    String s2 = r.readLine();
                    wifiSsid = (wifiConnected && s2 != null) ? s2.trim() : "";
                    ready = true;
                } catch (Exception e) {
                    message = "请重新下拉";
                }
                invalidate();
            }
        };

        @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            unit = Math.min(w / 560f, h / 298f);
            width = w / unit;
        }

        private void text(Canvas c, String s, float x, float y, float size, Paint.Align align, boolean bold) {
            pen.setStyle(Paint.Style.FILL);
            pen.setTextSize(size);
            pen.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            pen.setTextAlign(align);
            c.drawText(s, x, y - (pen.ascent()+pen.descent())/2, pen);
        }
        private void line(Canvas c, float ax, float ay, float bx, float by, float stroke) {
            pen.setStrokeWidth(stroke);
            c.drawLine(ax, ay, bx, by, pen);
        }
        private String ellipsize(String s, float maxW, float size) {
            pen.setTextSize(size);
            pen.setTypeface(Typeface.DEFAULT);
            if (pen.measureText(s) <= maxW) return s;
            int n = s.length();
            while (n > 1 && pen.measureText(s.substring(0, n) + "…") > maxW) n--;
            return s.substring(0, n) + "…";
        }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            if (unit <= 0) return;
            c.save();
            c.scale(unit, unit);
            pen.setColor(Color.WHITE);
            c.drawRect(0, 0, width, 288, pen);
            pen.setColor(Color.BLACK);
            text(c, "前光", 30, 35, 22, Paint.Align.LEFT, true);
            if (!message.isEmpty()) {
                text(c, message, width/2, 35, 16, Paint.Align.CENTER, false);
            } else {
                text(c, clock, width/2, 35, 22, Paint.Align.CENTER, true);
            }
            if (ready) {
                text(c, battery+"%", width-108, 35, 16, Paint.Align.RIGHT, false);
                pen.setStyle(Paint.Style.STROKE);
                pen.setStrokeWidth(1.4f);
                c.drawRect(width-101, 28, width-76, 42, pen);
                pen.setStyle(Paint.Style.FILL);
                c.drawRect(width-98, 31, width-98 + battery * .19f, 39, pen);
                c.drawRect(width-75, 32, width-73, 38, pen);
            }
            line(c,width-44,27,width-28,43,2);
            line(c,width-44,43,width-28,27,2);
            for (int i=0; i<2; i++) {
                float y=98+64*i;
                text(c,label[i],30,y,19,Paint.Align.LEFT,false);
                line(c,100,y,width-100,y,1.6f);
                if (ready) {
                    float x=100+(width-200)*level[i]/maximum[i];
                    c.drawRect(x-3,y-12,x+3,y+12,pen);
                    String value=i==0 ? level[0]+"%" : level[1]+" / 10";
                    text(c,value,width-30,y,17,Paint.Align.RIGHT,false);
                }
            }
            line(c,30,205,width-30,205,1);
            float quarter=width/4;
            line(c,quarter,224,quarter,264,1);
            line(c,2*quarter,224,2*quarter,264,1);
            line(c,3*quarter,224,3*quarter,264,1);
            String state=pending ? "切换中" : !wifi ? "关" : wifiConnected ? "已连" : "未连";
            if (!pending && wifi && wifiConnected && !wifiSsid.isEmpty()) {
                text(c,"Wi-Fi "+state,quarter/2+4,235,17,Paint.Align.CENTER,true);
                text(c,ellipsize(wifiSsid, quarter-16, 12),quarter/2+4,261,12,Paint.Align.CENTER,false);
            } else {
                text(c,"Wi-Fi "+state,quarter/2+4,244,17,Paint.Align.CENTER,!pending && wifiConnected);
            }
            text(c,"Wi-Fi 设置",quarter*1.5f,244,17,Paint.Align.CENTER,false);
            text(c,"反色 "+(invert ? "开" : "关"),quarter*2.5f,244,17,Paint.Align.CENTER,invert);
            text(c,"返回 Kobo",width-quarter/2-4,244,17,Paint.Align.CENTER,true);
            line(c,0,287,width,287,2);
            c.restore();
        }

        private int hit(float x, float y) {
            if (y>=288) return OUTSIDE;
            if (y<66) return x>=width-72 ? CLOSE : -1;
            if (y<205) return x>=75 && x<=width-75 ? (y<130 ? 0 : 1) : -1;
            return x<width/4 ? WIFI : x<width/2 ? PICKER : x<3*width/4 ? INVERT : EXIT;
        }
        private void slide(float x, boolean end) {
            int i=held;
            int n=Math.max(0, Math.min(maximum[i],Math.round((x-100)*maximum[i]/(width-200))));
            if (level[i]!=n) {
                level[i]=n;
                invalidate();
            }
            long now=SystemClock.uptimeMillis();
            if (n!=lastSent && (end || now-sentTime>=120)) {
                if (send(i==0 ? "light "+n : "warmth "+((n*24+5)/10))) {
                    sentTime=now;
                    lastSent=n;
                }
            }
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (unit<=0) return true;
            float x=e.getX()/unit, y=e.getY()/unit;
            int action=e.getActionMasked();
            if (action==MotionEvent.ACTION_DOWN) {
                x0=x; y0=y; held=hit(x,y);
                if (!ready && held!=CLOSE && held!=OUTSIDE) held=-1;
                lastSent=held==0 || held==1 ? level[held] : -1;
                sentTime=0;
            }
            if (action==MotionEvent.ACTION_CANCEL || e.getPointerCount()!=1) {
                held=-1;
                return true;
            }
            boolean up=action==MotionEvent.ACTION_UP;
            if (held==0 || held==1) {
                slide(x,up);
            } else if (up && held==hit(x,y) && Math.abs(x-x0)<22 && Math.abs(y-y0)<22) {
                switch (held) {
                    case CLOSE: case OUTSIDE: finish(); break;
                    case WIFI:
                        if (!pending && send(wifi ? "wifi 0" : "wifi 1")) {
                            pending=true; invalidate();
                        }
                        break;
                    case PICKER:
                        if (pending) { message="请等 Wi-Fi 切换完成"; invalidate(); }
                        else if (send("settings")) finish();
                        break;
                    case INVERT:
                        if (send(invert ? "invert 0" : "invert 1")) {
                            invert = !invert;
                            invalidate();
                        }
                        break;
                    case EXIT: if (send("exit")) { message="正在返回 Kobo"; invalidate(); } break;
                    default: break;
                }
            }
            if (up) held=-1;
            return true;
        }
    }
}

