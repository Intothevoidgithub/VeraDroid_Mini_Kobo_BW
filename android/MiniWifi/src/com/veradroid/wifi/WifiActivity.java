package com.veradroid.wifi;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class WifiActivity extends Activity {
    private static final String WIFI_DIR = "/dev/kfb/wifi";
    private static final File CMD_FILE = new File(WIFI_DIR, "cmd");
    private static final File STATUS_FILE = new File(WIFI_DIR, "status");
    private static final File SCAN_FILE = new File(WIFI_DIR, "scan");
    private static final File RESULT_FILE = new File(WIFI_DIR, "result");

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<WifiItem> items = new ArrayList<WifiItem>();
    private WifiAdapter adapter;

    private TextView tvStatus;
    private TextView tvMessage;
    private TextView tvEmpty;
    private Button btnToggle;
    private Button btnScan;
    private Button btnReset;

    private boolean polling = false;
    private boolean wifiEnabled = false;
    private boolean hostBusy = false;
    private String currentSsidDecoded = "";
    private String currentIp = "";
    private long lastStatusTs = -1;
    private long lastScanTs = -1;
    private long lastResultTs = -1;
    private boolean initialScanSent = false;

    private static final class WifiItem {
        final boolean saved;
        final boolean secured;
        final int bars;
        final String mgmt;
        final String rawSsid;
        final String displaySsid;
        final String hexSsid;

        WifiItem(boolean saved, boolean secured, int bars, String mgmt, String rawSsid) {
            this.saved = saved;
            this.secured = secured;
            this.bars = bars;
            this.mgmt = mgmt;
            this.rawSsid = rawSsid;
            byte[] bytes = decodeWpaEscapedBytes(rawSsid);
            this.displaySsid = new String(bytes, StandardCharsets.UTF_8);
            this.hexSsid = toHex(bytes);
        }
    }

    private final Runnable pollTask = new Runnable() {
        @Override
        public void run() {
            if (!polling) return;
            refreshFromHost();
            ui.postDelayed(this, hostBusy ? 500 : 1200);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        refreshFromHost();
        if (!initialScanSent) {
            initialScanSent = true;
            sendCmd("scan");
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        polling = true;
        ui.removeCallbacks(pollTask);
        ui.post(pollTask);
    }

    @Override
    protected void onPause() {
        polling = false;
        ui.removeCallbacks(pollTask);
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        closeAndExit();
    }

    private void closeAndExit() {
        polling = false;
        ui.removeCallbacks(pollTask);
        finish();
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                android.os.Process.killProcess(android.os.Process.myPid());
            }
        }, 120);
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private GradientDrawable boxDrawable(int bg, int strokeColor, int strokeDp, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(bg);
        d.setStroke(dp(strokeDp), strokeColor);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private Button makeBtn(String label, boolean primary) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(primary ? Color.WHITE : Color.BLACK);
        b.setBackground(boxDrawable(primary ? Color.BLACK : Color.WHITE, Color.BLACK, 1, 4));
        b.setPadding(dp(8), dp(10), dp(8), dp(10));
        b.setMinHeight(dp(44));
        b.setMinimumHeight(dp(44));
        return b;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        root.setPadding(dp(16), dp(16), dp(16), dp(12));

        // Header bar
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headerLp.bottomMargin = dp(10);

        TextView title = new TextView(this);
        title.setText("Wi-Fi 连接管理");
        title.setTextColor(Color.BLACK);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        header.addView(title, titleLp);

        Button btnClose = makeBtn("返回阅读", true);
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeAndExit();
            }
        });
        header.addView(btnClose);
        root.addView(header, headerLp);

        // Status box
        LinearLayout statusBox = new LinearLayout(this);
        statusBox.setOrientation(LinearLayout.VERTICAL);
        statusBox.setBackground(boxDrawable(0xFFF4F4F4, Color.BLACK, 1, 4));
        statusBox.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLp.bottomMargin = dp(10);

        tvStatus = new TextView(this);
        tvStatus.setText("正在读取 Wi-Fi 状态…");
        tvStatus.setTextColor(Color.BLACK);
        tvStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tvStatus.setTypeface(Typeface.DEFAULT_BOLD);
        statusBox.addView(tvStatus);

        tvMessage = new TextView(this);
        tvMessage.setText("提示：点击网络直接连接，长按已保存网络可改密码或忘记");
        tvMessage.setTextColor(0xFF333333);
        tvMessage.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        LinearLayout.LayoutParams msgLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        msgLp.topMargin = dp(4);
        statusBox.addView(tvMessage, msgLp);

        root.addView(statusBox, statusLp);

        // Action row
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actionsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionsLp.bottomMargin = dp(10);

        btnScan = makeBtn("刷新扫描", false);
        btnScan.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setLocalMsg("正在扫描附近 Wi-Fi…", true);
                sendCmd("scan");
            }
        });

        btnReset = makeBtn("重置芯片", false);
        btnReset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setLocalMsg("正在重置 Wi-Fi 芯片（约 5 秒）…", true);
                sendCmd("reset");
            }
        });

        btnToggle = makeBtn("开 Wi-Fi", false);
        btnToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (wifiEnabled) {
                    setLocalMsg("正在关闭 Wi-Fi…", true);
                    sendCmd("off");
                } else {
                    setLocalMsg("正在开启 Wi-Fi 并重连…", true);
                    sendCmd("on");
                }
            }
        });

        Button btnManual = makeBtn("手动添加", false);
        btnManual.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showManualAddDialog();
            }
        });

        Button[] rowBtns = new Button[] { btnScan, btnReset, btnToggle, btnManual };
        for (int i = 0; i < rowBtns.length; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = dp(6);
            actions.addView(rowBtns[i], lp);
        }
        root.addView(actions, actionsLp);

        // Divider
        View div = new View(this);
        div.setBackgroundColor(Color.BLACK);
        root.addView(div, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(2)));

        // Empty hint
        tvEmpty = new TextView(this);
        tvEmpty.setText("暂无扫描结果，请点击上方「刷新扫描」或「重置芯片」");
        tvEmpty.setTextColor(0xFF444444);
        tvEmpty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tvEmpty.setGravity(Gravity.CENTER);
        tvEmpty.setPadding(dp(12), dp(28), dp(12), dp(28));
        root.addView(tvEmpty);

        // Network list
        ListView listView = new ListView(this);
        listView.setBackgroundColor(Color.WHITE);
        listView.setDivider(new ColorDrawable(0xFFCCCCCC));
        listView.setDividerHeight(dp(1));
        listView.setCacheColorHint(Color.WHITE);
        adapter = new WifiAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= items.size()) return;
                onNetworkClicked(items.get(position));
            }
        });
        listView.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= items.size()) return true;
                showNetworkMenu(items.get(position));
                return true;
            }
        });
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(listView, listLp);

        setContentView(root);
    }

    private void setLocalMsg(String msg, boolean busy) {
        hostBusy = busy;
        tvMessage.setText(msg);
    }

    private void onNetworkClicked(WifiItem item) {
        if (item.displaySsid.equals(currentSsidDecoded) && currentIp.length() > 0) {
            tvMessage.setText("已连接到「" + item.displaySsid + "」(" + currentIp + ")，长按可忘记或重设密码");
            return;
        }
        if (item.saved) {
            setLocalMsg("正在连接已保存网络「" + item.displaySsid + "」…", true);
            sendCmd("connect " + item.hexSsid);
        } else if (!item.secured) {
            setLocalMsg("正在连接开放网络「" + item.displaySsid + "」…", true);
            sendCmd("connect " + item.hexSsid + " OPEN");
        } else {
            showPasswordDialog(item);
        }
    }

    private void showNetworkMenu(final WifiItem item) {
        List<String> opts = new ArrayList<String>();
        final List<Integer> actions = new ArrayList<Integer>();
        if (item.saved) {
            opts.add("直接连接");
            actions.add(1);
        }
        if (item.secured) {
            opts.add("输入/修改密码连接");
            actions.add(2);
        } else {
            opts.add("作为开放网络连接");
            actions.add(3);
        }
        if (item.saved) {
            opts.add("忘记此网络");
            actions.add(4);
        }
        new AlertDialog.Builder(this)
                .setTitle(item.displaySsid)
                .setItems(opts.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        int act = actions.get(which);
                        if (act == 1) {
                            setLocalMsg("正在连接「" + item.displaySsid + "」…", true);
                            sendCmd("connect " + item.hexSsid);
                        } else if (act == 2) {
                            showPasswordDialog(item);
                        } else if (act == 3) {
                            setLocalMsg("正在连接开放网络「" + item.displaySsid + "」…", true);
                            sendCmd("connect " + item.hexSsid + " OPEN");
                        } else if (act == 4) {
                            setLocalMsg("正在忘记「" + item.displaySsid + "」…", true);
                            sendCmd("forget " + item.hexSsid);
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showPasswordDialog(final WifiItem item) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(12), dp(20), dp(4));

        final EditText et = new EditText(this);
        et.setHint("请输入 Wi-Fi 密码（至少 8 位）");
        et.setSingleLine(true);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        box.addView(et);

        CheckBox cb = new CheckBox(this);
        cb.setText("显示密码");
        cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                int pos = et.getSelectionEnd();
                et.setInputType(InputType.TYPE_CLASS_TEXT | (isChecked
                        ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                        : InputType.TYPE_TEXT_VARIATION_PASSWORD));
                if (pos >= 0) et.setSelection(pos);
            }
        });
        box.addView(cb);

        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("连接到 " + item.displaySsid)
                .setView(box)
                .setPositiveButton("连接", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String psk = et.getText().toString();
                        if (psk.length() == 0) {
                            tvMessage.setText("密码不能为空");
                            return;
                        }
                        String hexPsk = toHex(psk.getBytes(StandardCharsets.UTF_8));
                        setLocalMsg("正在连接「" + item.displaySsid + "」…", true);
                        sendCmd("connect " + item.hexSsid + " " + hexPsk);
                    }
                })
                .setNegativeButton("取消", null)
                .create();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
        dlg.show();
    }

    private void showManualAddDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(12), dp(20), dp(4));

        final EditText etSsid = new EditText(this);
        etSsid.setHint("Wi-Fi 名称 (SSID)");
        etSsid.setSingleLine(true);
        etSsid.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        box.addView(etSsid);

        final EditText etPsk = new EditText(this);
        etPsk.setHint("密码（开放网络可留空）");
        etPsk.setSingleLine(true);
        etPsk.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        etPsk.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        box.addView(etPsk);

        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("手动连接 Wi-Fi")
                .setView(box)
                .setPositiveButton("连接", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String ssid = etSsid.getText().toString().trim();
                        String psk = etPsk.getText().toString();
                        if (ssid.length() == 0) {
                            tvMessage.setText("请输入 Wi-Fi 名称");
                            return;
                        }
                        String hexSsid = toHex(ssid.getBytes(StandardCharsets.UTF_8));
                        setLocalMsg("正在连接「" + ssid + "」…", true);
                        if (psk.length() == 0) {
                            sendCmd("connect " + hexSsid + " OPEN");
                        } else {
                            sendCmd("connect " + hexSsid + " " + toHex(psk.getBytes(StandardCharsets.UTF_8)));
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .create();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
        dlg.show();
    }

    private void sendCmd(final String line) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                FileOutputStream fos = null;
                try {
                    fos = new FileOutputStream(CMD_FILE);
                    fos.write((line + "\n").getBytes(StandardCharsets.UTF_8));
                    fos.flush();
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            hostBusy = false;
                            tvMessage.setText("无法联系宿主服务：" + e.getMessage());
                        }
                    });
                } finally {
                    if (fos != null) {
                        try { fos.close(); } catch (Exception ignored) {}
                    }
                }
            }
        }).start();
    }

    private void refreshFromHost() {
        Map<String, String> st = readKv(STATUS_FILE);
        long stTs = parseLong(st.get("ts"), -1);
        if (stTs != lastStatusTs && !st.isEmpty()) {
            lastStatusTs = stTs;
            wifiEnabled = "1".equals(st.get("enabled"));
            String rawSsid = st.get("ssid");
            currentSsidDecoded = (rawSsid != null && rawSsid.length() > 0)
                    ? new String(decodeWpaEscapedBytes(rawSsid), StandardCharsets.UTF_8)
                    : "";
            currentIp = st.get("ip") != null ? st.get("ip") : "";
            String state = st.get("state") != null ? st.get("state") : "";

            btnToggle.setText(wifiEnabled ? "关 Wi-Fi" : "开 Wi-Fi");
            if (!wifiEnabled) {
                tvStatus.setText("Wi-Fi 已关闭");
            } else if (currentSsidDecoded.length() > 0 && currentIp.length() > 0) {
                tvStatus.setText("已连接：" + currentSsidDecoded + "  (" + currentIp + ")");
            } else if (currentSsidDecoded.length() > 0) {
                tvStatus.setText("已关联：" + currentSsidDecoded + "（正在等待 IP…）");
            } else if (state.length() > 0 && !"DOWN".equals(state)) {
                tvStatus.setText("Wi-Fi 已开启 · 未连接 (" + state + ")");
            } else {
                tvStatus.setText("Wi-Fi 已开启 · 未连接");
            }
        }

        Map<String, String> res = readKv(RESULT_FILE);
        long rTs = parseLong(res.get("ts"), -1);
        if (rTs != lastResultTs && !res.isEmpty()) {
            lastResultTs = rTs;
            hostBusy = "1".equals(res.get("busy"));
            String msg = res.get("msg");
            if (msg != null && msg.length() > 0) {
                tvMessage.setText(msg);
            }
        }

        readScanFile();
    }

    private void readScanFile() {
        if (!SCAN_FILE.isFile()) return;
        BufferedReader br = null;
        try {
            br = new BufferedReader(new InputStreamReader(new FileInputStream(SCAN_FILE), StandardCharsets.UTF_8));
            String first = br.readLine();
            long ts = -1;
            if (first != null && first.startsWith("#ts=")) {
                ts = parseLong(first.substring(4), -1);
                if (ts == lastScanTs && !items.isEmpty()) {
                    return;
                }
                lastScanTs = ts;
            }
            List<WifiItem> parsed = new ArrayList<WifiItem>();
            if (first != null && !first.startsWith("#")) {
                WifiItem w = parseScanLine(first);
                if (w != null) parsed.add(w);
            }
            String line;
            while ((line = br.readLine()) != null) {
                WifiItem w = parseScanLine(line);
                if (w != null) parsed.add(w);
            }
            Collections.sort(parsed, new Comparator<WifiItem>() {
                @Override
                public int compare(WifiItem a, WifiItem b) {
                    boolean ac = a.displaySsid.equals(currentSsidDecoded) && currentIp.length() > 0;
                    boolean bc = b.displaySsid.equals(currentSsidDecoded) && currentIp.length() > 0;
                    if (ac != bc) return ac ? -1 : 1;
                    if (a.saved != b.saved) return a.saved ? -1 : 1;
                    if (a.bars != b.bars) return b.bars - a.bars;
                    return a.displaySsid.compareToIgnoreCase(b.displaySsid);
                }
            });
            items.clear();
            items.addAll(parsed);
            adapter.notifyDataSetChanged();
            tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        } catch (Exception ignored) {
        } finally {
            if (br != null) {
                try { br.close(); } catch (Exception ignored) {}
            }
        }
    }

    private static WifiItem parseScanLine(String line) {
        String[] p = line.split("\t", 5);
        if (p.length < 5 || p[4].length() == 0) return null;
        boolean saved = "y".equals(p[0]);
        boolean secured = "y".equals(p[1]);
        int bars = 1;
        try { bars = Integer.parseInt(p[2]); } catch (Exception ignored) {}
        return new WifiItem(saved, secured, bars, p[3], p[4]);
    }

    private static Map<String, String> readKv(File f) {
        Map<String, String> m = new HashMap<String, String>();
        if (!f.isFile()) return m;
        BufferedReader br = null;
        try {
            br = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8));
            String line;
            while ((line = br.readLine()) != null) {
                int eq = line.indexOf('=');
                if (eq > 0) {
                    m.put(line.substring(0, eq), line.substring(eq + 1));
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (br != null) {
                try { br.close(); } catch (Exception ignored) {}
            }
        }
        return m;
    }

    private static long parseLong(String s, long def) {
        if (s == null) return def;
        try { return Long.parseLong(s.trim()); } catch (Exception e) { return def; }
    }

    private static byte[] decodeWpaEscapedBytes(String s) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int n = s.length();
        for (int i = 0; i < n; i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 3 < n && s.charAt(i + 1) == 'x') {
                int hi = Character.digit(s.charAt(i + 2), 16);
                int lo = Character.digit(s.charAt(i + 3), 16);
                if (hi >= 0 && lo >= 0) {
                    out.write((hi << 4) | lo);
                    i += 3;
                    continue;
                }
            }
            byte[] b = String.valueOf(c).getBytes(StandardCharsets.UTF_8);
            out.write(b, 0, b.length);
        }
        return out.toByteArray();
    }

    private static String toHex(byte[] data) {
        char[] hex = "0123456789abcdef".toCharArray();
        char[] out = new char[data.length * 2];
        for (int i = 0; i < data.length; i++) {
            int v = data[i] & 0xFF;
            out[i * 2] = hex[v >>> 4];
            out[i * 2 + 1] = hex[v & 0x0F];
        }
        return new String(out);
    }

    private static String signalBars(int bars) {
        if (bars < 1) bars = 1;
        if (bars > 5) bars = 5;
        StringBuilder sb = new StringBuilder(5);
        for (int i = 0; i < 5; i++) sb.append(i < bars ? '#' : '-');
        return sb.toString();
    }

    private final class WifiAdapter extends BaseAdapter {
        @Override
        public int getCount() { return items.size(); }

        @Override
        public Object getItem(int position) { return items.get(position); }

        @Override
        public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout row;
            TextView tvName;
            TextView tvMeta;
            if (convertView instanceof LinearLayout && convertView.getTag() instanceof TextView[]) {
                row = (LinearLayout) convertView;
                TextView[] holder = (TextView[]) row.getTag();
                tvName = holder[0];
                tvMeta = holder[1];
            } else {
                row = new LinearLayout(WifiActivity.this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(dp(10), dp(12), dp(10), dp(12));
                row.setBackgroundColor(Color.WHITE);

                tvName = new TextView(WifiActivity.this);
                tvName.setTextColor(Color.BLACK);
                tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
                tvName.setTypeface(Typeface.DEFAULT_BOLD);
                row.addView(tvName);

                tvMeta = new TextView(WifiActivity.this);
                tvMeta.setTextColor(0xFF444444);
                tvMeta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                mlp.topMargin = dp(3);
                row.addView(tvMeta, mlp);

                row.setTag(new TextView[] { tvName, tvMeta });
            }

            WifiItem item = items.get(position);
            boolean isCur = item.displaySsid.equals(currentSsidDecoded) && currentIp.length() > 0;
            tvName.setText((isCur ? "✓ " : "") + item.displaySsid);
            String tag = isCur ? "已连接" : (item.saved ? "已保存" : (item.secured ? "需密码" : "开放"));
            String sec = item.secured ? item.mgmt : "无加密";
            tvMeta.setText(tag + "  ·  信号 " + signalBars(item.bars) + "  ·  " + sec);
            row.setBackgroundColor(isCur ? 0xFFEEEEEE : Color.WHITE);
            return row;
        }
    }
}
