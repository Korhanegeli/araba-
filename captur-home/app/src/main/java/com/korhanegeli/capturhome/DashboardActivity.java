package com.korhanegeli.capturhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.RemoteException;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Surface;
import android.view.SurfaceControlViewHost;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * MOLA • CAPTUR dashboard.
 *
 * Tarmac remains the independent CarPlay receiver. This launcher only hosts Tarmac's documented
 * dashboard-map service and opens Tarmac's exported CarPlay screen when the driver taps CarPlay.
 * It never copies, modifies, or repackages Tarmac's authentication assets.
 */
public final class DashboardActivity extends Activity {
    private static final int BG = Color.rgb(11, 16, 22);
    private static final int PANEL = Color.rgb(24, 32, 42);
    private static final int PANEL_ALT = Color.rgb(31, 41, 53);
    private static final int RED = Color.rgb(220, 53, 58);
    private static final int WHITE = Color.rgb(245, 247, 250);
    private static final int MUTED = Color.rgb(150, 164, 180);

    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private TextView clockText;
    private TextView tarmacStatusText;
    private TextView molaStatusText;
    private TarmacMapPanel mapPanel;

    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            if (clockText != null) {
                SimpleDateFormat format = new SimpleDateFormat("HH:mm  •  EEEE, d MMMM", new Locale("tr", "TR"));
                clockText.setText(format.format(new Date()));
            }
            clockHandler.postDelayed(this, 30_000L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        mapPanel = new TarmacMapPanel(this, this::updateTarmacStatus);
        setContentView(buildDashboard());
        clockHandler.post(clockTick);
        updateMolaStatus();
    }

    @Override
    protected void onStart() {
        super.onStart();
        mapPanel.start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateMolaStatus();
    }

    @Override
    protected void onStop() {
        mapPanel.stop();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        clockHandler.removeCallbacks(clockTick);
        super.onDestroy();
    }

    private View buildDashboard() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(BG);
        page.setPadding(dp(22), dp(16), dp(22), dp(16));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        TextView title = text("MOLA", 29, RED, true);
        TextView subtitle = text("CAPTUR  •  ARAÇ EKRANI", 11, MUTED, true);
        brand.addView(title);
        brand.addView(subtitle);
        header.addView(brand, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        clockText = text("", 16, WHITE, true);
        clockText.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        header.addView(clockText, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(54)));
        page.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(62)));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.HORIZONTAL);
        page.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams leftParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.58f);
        leftParams.setMarginEnd(dp(18));
        content.addView(left, leftParams);

        TextView mapHeading = text("CARPLAY  /  CANLI NAVİGASYON", 14, WHITE, true);
        mapHeading.setGravity(Gravity.CENTER_VERTICAL);
        left.addView(mapHeading, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34)));

        LinearLayout.LayoutParams mapParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        mapParams.topMargin = dp(7);
        mapParams.bottomMargin = dp(14);
        left.addView(mapPanel, mapParams);

        LinearLayout primaryActions = new LinearLayout(this);
        primaryActions.setOrientation(LinearLayout.HORIZONTAL);
        primaryActions.setGravity(Gravity.CENTER_VERTICAL);
        left.addView(primaryActions, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(82)));
        addAction(primaryActions, "CARPLAY", "iPhone bağlantısını aç", true, this::openCarPlay, 1f);
        addAction(primaryActions, "MOLA MEDYA", "TV • Radyo • YouTube", false, this::openMola, 1f);
        addAction(primaryActions, "UYGULAMALAR", "Yüklü uygulamalar", false, this::showApps, 1f);

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rightParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        content.addView(right, rightParams);

        LinearLayout statusCard = panel(PANEL);
        statusCard.setOrientation(LinearLayout.VERTICAL);
        statusCard.setPadding(dp(18), dp(14), dp(18), dp(14));
        statusCard.addView(text("SİSTEM DURUMU", 12, MUTED, true));
        tarmacStatusText = text("Tarmac aranıyor…", 16, WHITE, true);
        LinearLayout.LayoutParams statusLine = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLine.topMargin = dp(9);
        statusCard.addView(tarmacStatusText, statusLine);
        molaStatusText = text("MOLA kontrol ediliyor…", 14, MUTED, false);
        LinearLayout.LayoutParams molaLine = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        molaLine.topMargin = dp(5);
        statusCard.addView(molaStatusText, molaLine);
        right.addView(statusCard, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(112)));

        TextView shortcuts = text("HIZLI ERİŞİM", 13, WHITE, true);
        LinearLayout.LayoutParams shortcutTitle = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(39));
        shortcutTitle.topMargin = dp(8);
        right.addView(shortcuts, shortcutTitle);

        LinearLayout rowOne = new LinearLayout(this);
        rowOne.setOrientation(LinearLayout.HORIZONTAL);
        right.addView(rowOne, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        addAction(rowOne, "MOLA", "Medya merkezini aç", true, this::openMola, 1f);
        addAction(rowOne, "BLUETOOTH", "iPhone eşleştirme", false, this::openBluetooth, 1f);

        LinearLayout rowTwo = new LinearLayout(this);
        rowTwo.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowTwoParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        rowTwoParams.topMargin = dp(12);
        right.addView(rowTwo, rowTwoParams);
        addAction(rowTwo, "UYGULAMALAR", "Uygulama listesini aç", false, this::showApps, 1f);
        addAction(rowTwo, "AYARLAR", "Android ayarları", false, this::openSettings, 1f);

        TextView footer = text("Tarmac bağlantıyı yönetir. MOLA arayüzü ve medya uygulaması ayrı kalır.", 11, MUTED, false);
        footer.setMaxLines(2);
        footer.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        footerParams.topMargin = dp(8);
        right.addView(footer, footerParams);

        return page;
    }

    private void addAction(LinearLayout row, String title, String subtitle, boolean primary, Runnable action, float weight) {
        LinearLayout tile = panel(primary ? RED : PANEL_ALT);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setPadding(dp(13), dp(10), dp(13), dp(10));
        TextView titleView = text(title, 15, WHITE, true);
        titleView.setMaxLines(1);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        TextView subtitleView = text(subtitle, 10, primary ? Color.rgb(255, 226, 226) : MUTED, false);
        subtitleView.setMaxLines(2);
        subtitleView.setEllipsize(TextUtils.TruncateAt.END);
        tile.addView(titleView);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subParams.topMargin = dp(5);
        tile.addView(subtitleView, subParams);
        tile.setFocusable(true);
        tile.setClickable(true);
        tile.setOnClickListener(v -> action.run());

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight);
        params.setMarginEnd(dp(9));
        row.addView(tile, params);
    }

    private TextView text(String value, int sp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextColor(color);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private LinearLayout panel(int color) {
        LinearLayout layout = new LinearLayout(this);
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(17));
        background.setStroke(dp(1), Color.rgb(47, 58, 72));
        layout.setBackground(background);
        return layout;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void updateTarmacStatus(String value) {
        if (tarmacStatusText != null) tarmacStatusText.setText(value);
    }

    private void updateMolaStatus() {
        ResolveInfo mola = findMolaApp();
        if (molaStatusText != null) {
            molaStatusText.setText(mola == null ? "MOLA uygulaması bulunamadı" : "MOLA yüklü: " + mola.loadLabel(getPackageManager()));
        }
    }

    private ResolveInfo findMolaApp() {
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = getPackageManager().queryIntentActivities(launcher, 0);
        for (ResolveInfo app : apps) {
            String packageName = app.activityInfo.packageName;
            String label = String.valueOf(app.loadLabel(getPackageManager())).toLowerCase(new Locale("tr", "TR"));
            if (!packageName.equals(getPackageName()) &&
                    (packageName.startsWith("me.app.fermataX") || packageName.startsWith("me.aap.fermata") || label.contains("mola"))) {
                return app;
            }
        }
        return null;
    }

    private Intent launchIntent(ResolveInfo app) {
        return new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(new ComponentName(app.activityInfo.packageName, app.activityInfo.name))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
    }

    private void openMola() {
        ResolveInfo mola = findMolaApp();
        if (mola == null) {
            Toast.makeText(this, "MOLA uygulaması bu cihazda bulunamadı.", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            startActivity(launchIntent(mola));
        } catch (Exception error) {
            Toast.makeText(this, "MOLA açılamadı: " + error.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void openCarPlay() {
        mapPanel.openCarPlay();
    }

    private void openBluetooth() {
        try {
            startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
        } catch (Exception error) {
            openSettings();
        }
    }

    private void openSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        } catch (Exception error) {
            Toast.makeText(this, "Android ayarları açılamadı.", Toast.LENGTH_SHORT).show();
        }
    }

    private void showApps() {
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = new ArrayList<>(getPackageManager().queryIntentActivities(launcher, PackageManager.MATCH_DEFAULT_ONLY));
        Collections.sort(apps, (a, b) -> String.valueOf(a.loadLabel(getPackageManager()))
                .compareToIgnoreCase(String.valueOf(b.loadLabel(getPackageManager()))));
        if (apps.isEmpty()) {
            Toast.makeText(this, "Başlatılabilir uygulama bulunamadı.", Toast.LENGTH_SHORT).show();
            return;
        }
        CharSequence[] names = new CharSequence[apps.size()];
        for (int i = 0; i < apps.size(); i++) names[i] = apps.get(i).loadLabel(getPackageManager());
        new AlertDialog.Builder(this)
                .setTitle("Uygulamalar")
                .setItems(names, (dialog, which) -> {
                    try {
                        startActivity(launchIntent(apps.get(which)));
                    } catch (Exception error) {
                        Toast.makeText(this, "Uygulama açılamadı.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Kapat", null)
                .show();
    }
}

/** Hosts the live CarPlay dashboard map exported by Tarmac's launcher-integration service. */
final class TarmacMapPanel extends FrameLayout {
    private static final String ACTION = "com.shihab.diplay.action.EMBED_MAP";
    private static final String CARPLAY_ACTIVITY = "com.shilapi.xcertplay.CarPlayHostActivity";
    private static final Set<String> RECEIVER_PACKAGES = new HashSet<>();
    private static final int MSG_ATTACH = 1;
    private static final int MSG_RESIZE = 2;
    private static final int MSG_DETACH = 3;
    private static final int MSG_ATTACHED = 101;
    private static final int MSG_STREAM_STATE = 102;
    private static final int MSG_ERROR = 199;

    static {
        RECEIVER_PACKAGES.add("com.altair571.tarmac");
        RECEIVER_PACKAGES.add("com.altair571.tarmac.hudtest");
        RECEIVER_PACKAGES.add("com.shihab.diplay");
        RECEIVER_PACKAGES.add("com.shihab.diplay.hudtest");
    }

    private final SurfaceView map = new SurfaceView(getContext());
    private final TextView status = new TextView(getContext());
    private final StatusListener listener;
    private Messenger service;
    private boolean bound;
    private boolean surfaceReady;
    private boolean attached;
    private String receiverPackage;

    interface StatusListener {
        void onStatus(String value);
    }

    private final Messenger replies = new Messenger(new Handler(Looper.getMainLooper()) {
        @Override
        public void handleMessage(Message message) {
            handleReply(message);
        }
    });

    private final ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            service = new Messenger(binder);
            updateStatus("Tarmac bulundu • Harita servisi hazır");
            requestMap();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            service = null;
            attached = false;
            showStatus("Tarmac bağlantısı kesildi. CarPlay için dokun.");
            updateStatus("Tarmac servisi yeniden bağlanmayı bekliyor");
        }
    };

    TarmacMapPanel(Context context, StatusListener listener) {
        super(context);
        this.listener = listener;
        setBackgroundColor(Color.rgb(5, 8, 12));
        map.setBackgroundColor(Color.BLACK);
        addView(map, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        status.setTextColor(Color.WHITE);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(20), dp(16), dp(20), dp(16));
        status.setBackgroundColor(Color.rgb(19, 27, 36));
        addView(status, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        showStatus("CarPlay haritası burada görünecek. Tarmac bağlantısı bekleniyor.");

        setOnClickListener(v -> openCarPlay());
        status.setOnClickListener(v -> openCarPlay());

        map.setOnClickListener(v -> openCarPlay());
        map.getHolder().addCallback(new SurfaceHolder.Callback() {
            @Override
            public void surfaceCreated(SurfaceHolder holder) {
                surfaceReady = true;
                requestMap();
            }

            @Override
            public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
                if (attached) {
                    send(MSG_RESIZE, data -> {
                        data.putInt("width", width);
                        data.putInt("height", height);
                    });
                } else {
                    requestMap();
                }
            }

            @Override
            public void surfaceDestroyed(SurfaceHolder holder) {
                if (attached) send(MSG_DETACH, data -> {});
                attached = false;
                surfaceReady = false;
            }
        });
    }

    void start() {
        Intent query = new Intent(ACTION);
        List<android.content.pm.ResolveInfo> services = getContext().getPackageManager()
                .queryIntentServices(query, 0);
        android.content.pm.ServiceInfo match = null;
        for (android.content.pm.ResolveInfo resolve : services) {
            if (resolve.serviceInfo != null && RECEIVER_PACKAGES.contains(resolve.serviceInfo.packageName)) {
                match = resolve.serviceInfo;
                break;
            }
        }
        if (match == null) {
            receiverPackage = findInstalledReceiver();
            showStatus("Tarmac 0.5.0 kuruluysa CarPlay'i açmak için dokun. Canlı harita servisi bulunamadı.");
            updateStatus(receiverPackage == null ? "Tarmac kurulu değil" : "Tarmac yüklü • Harita servisi bulunamadı");
            return;
        }

        receiverPackage = match.packageName;
        Intent bindIntent = new Intent(ACTION);
        bindIntent.setComponent(new ComponentName(match.packageName, match.name));
        bound = getContext().bindService(bindIntent, connection, Context.BIND_AUTO_CREATE);
        if (bound) {
            showStatus("Tarmac harita servisine bağlanıyor…");
            updateStatus("Tarmac servisine bağlanıyor");
        } else {
            showStatus("Tarmac servis bağlantısı kurulamadı. CarPlay için dokun.");
            updateStatus("Tarmac servisine bağlanılamadı");
        }
    }

    void stop() {
        if (attached) send(MSG_DETACH, data -> {});
        attached = false;
        if (bound) {
            try {
                getContext().unbindService(connection);
            } catch (IllegalArgumentException ignored) {
                // Already unbound by Android.
            }
        }
        bound = false;
        service = null;
        map.setChildSurfacePackage(null);
    }

    void openCarPlay() {
        String pkg = receiverPackage != null ? receiverPackage : findInstalledReceiver();
        if (pkg == null) {
            Toast.makeText(getContext(), "Önce resmî Tarmac APK'sını yükle.", Toast.LENGTH_LONG).show();
            return;
        }
        Intent carPlay = new Intent().setComponent(new ComponentName(pkg, CARPLAY_ACTIVITY));
        carPlay.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            getContext().startActivity(carPlay);
            return;
        } catch (Exception ignored) {
            // Older Tarmac builds may expose only the app's regular launch entry.
        }
        Intent launch = getContext().getPackageManager().getLaunchIntentForPackage(pkg);
        if (launch != null) {
            try {
                getContext().startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception error) {
                Toast.makeText(getContext(), "Tarmac açılamadı: " + error.getMessage(), Toast.LENGTH_LONG).show();
            }
        } else {
            Toast.makeText(getContext(), "Tarmac uygulaması başlatılamadı.", Toast.LENGTH_LONG).show();
        }
    }

    private String findInstalledReceiver() {
        PackageManager pm = getContext().getPackageManager();
        for (String pkg : new String[]{"com.altair571.tarmac", "com.altair571.tarmac.hudtest", "com.shihab.diplay", "com.shihab.diplay.hudtest"}) {
            try {
                pm.getPackageInfo(pkg, 0);
                return pkg;
            } catch (PackageManager.NameNotFoundException ignored) {
                // Try the next known package.
            }
        }
        return null;
    }

    private void requestMap() {
        if (service == null || !surfaceReady || attached || map.getWidth() <= 0 || map.getHeight() <= 0) return;
        IBinder token = map.getHostToken();
        if (token == null || map.getDisplay() == null) return;
        send(MSG_ATTACH, data -> {
            data.putBinder("hostToken", token);
            data.putInt("displayId", map.getDisplay().getDisplayId());
            data.putInt("width", map.getWidth());
            data.putInt("height", map.getHeight());
        });
    }

    private void handleReply(Message message) {
        if (message.what == MSG_ATTACHED) {
            Bundle data = message.getData();
            data.setClassLoader(SurfaceControlViewHost.SurfacePackage.class.getClassLoader());
            @SuppressWarnings("deprecation")
            SurfaceControlViewHost.SurfacePackage surfacePackage =
                    (SurfaceControlViewHost.SurfacePackage) data.getParcelable("surfacePackage");
            if (surfacePackage == null) {
                showStatus("Tarmac harita yüzeyini göndermedi. CarPlay'i yine de açabilirsin.");
                return;
            }
            map.setChildSurfacePackage(surfacePackage);
            attached = true;
            status.setVisibility(GONE);
            updateStatus("Tarmac • Canlı harita alanı hazır");
        } else if (message.what == MSG_STREAM_STATE) {
            boolean active = message.getData().getBoolean("streamActive");
            updateStatus(active ? "Tarmac • CarPlay haritası yayınlanıyor" : "Tarmac • CarPlay haritası bekleniyor");
        } else if (message.what == MSG_ERROR) {
            attached = false;
            String error = message.getData().getString("error", "");
            if ("disabled".equals(error)) {
                showStatus("Tarmac ayarlarında “Share the live map with other launchers” seçeneğini aç.");
                updateStatus("Tarmac bulundu • Harita paylaşımı kapalı");
            } else if ("unsupported".equals(error)) {
                showStatus("Canlı harita için Android 11 veya daha yeni sürüm gerekir.");
                updateStatus("Android sürümü canlı harita için desteklenmiyor");
            } else {
                showStatus("Tarmac haritası alınamadı. CarPlay için buraya dokun.");
                updateStatus("Tarmac harita servisi yanıt vermedi");
            }
        }
    }

    private interface BundleWriter {
        void write(Bundle data);
    }

    private void send(int what, BundleWriter writer) {
        Messenger target = service;
        if (target == null) return;
        Message message = Message.obtain(null, what);
        message.setData(new Bundle());
        writer.write(message.getData());
        message.replyTo = replies;
        try {
            target.send(message);
        } catch (RemoteException error) {
            service = null;
            attached = false;
            showStatus("Tarmac bağlantısı koptu. CarPlay için dokun.");
            updateStatus("Tarmac servisi bağlantısı koptu");
        }
    }

    private void showStatus(String value) {
        status.setText(value);
        status.setVisibility(VISIBLE);
    }

    private void updateStatus(String value) {
        if (listener != null) listener.onStatus(value);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
