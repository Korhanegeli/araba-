package com.korhanegeli.capturdiagnostic;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.database.Cursor;
import android.net.Uri;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.view.InputDevice;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.provider.Settings;
import android.provider.DocumentsContract;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class MainActivity extends Activity {
    private static final int REQUEST_BT = 7101;
    private static final int REQUEST_USB_TREE = 7102;
    private static final int REQUEST_STORAGE = 7103;
    private String pickerLaunchFailure = "";
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private TextView statusView;
    private TextView resultView;
    private Button scanButton;
    private Button obdButton;
    private Button screenReportButton;
    private Button exportReportButton;
    private Button previousPageButton;
    private Button nextPageButton;
    private TextView pageCounter;
    private LinearLayout pageNavigation;
    private ScrollView reportScrollView;
    private TextView footView;
    private final List<String> reportPages = new ArrayList<>();
    private int reportPageIndex = 0;
    private boolean viewingReport = false;
    private String latestReport = "";
    private File cachedReportFile;
    private String latestSummary = "Henüz tarama yapılmadı.";
    private static final String[] CAN_WORDS = {
            "canbus", "can_bus", "can.", "vehicle", "mcu", "obd", "syu", "wits",
            "tlink", "zlink", "tima", "carservice", "car_service", "climate", "steering", "radio", "launcher", "wheel", "door", "gear", "serial",
            "uart", "rn v1", "rn_", "fermata", "mola", "tarmac", "altair571"
    };

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        cachedReportFile = new File(getCacheDir(), "captur_latest_report.txt");
        if (cachedReportFile.isFile() && cachedReportFile.length() > 0) {
            try (FileInputStream in = new FileInputStream(cachedReportFile);
                 java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
                latestReport = out.toString("UTF-8");
                latestSummary = makeSummary(latestReport);
            } catch (Exception ignored) { latestReport = ""; }
        }
        buildUi();
        if (Build.VERSION.SDK_INT >= 31 &&
                checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, REQUEST_BT);
        }
    }

    private void buildUi() {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(14), dp(18), dp(14));
        root.setBackgroundColor(0xFF101216);

        TextView title = new TextView(this);
        title.setText("CAPTUR  /  DERİN TEŞHİS");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(23);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setPadding(0, 0, 0, dp(8));
        root.addView(title, new LinearLayout.LayoutParams(-1, dp(44)));

        TextView sub = new TextView(this);
        sub.setText("Multimedya + tüm görünür sistem envanteri • Salt-okunur");
        sub.setTextColor(0xFFB8BEC9);
        sub.setTextSize(13);
        root.addView(sub, new LinearLayout.LayoutParams(-1, dp(30)));

        scanButton = makeButton("TAM TARAMA BAŞLAT", 0xFFB3262D);
        root.addView(scanButton, new LinearLayout.LayoutParams(-1, dp(54)));
        scanButton.setOnClickListener(v -> startScan());

        obdButton = makeButton("ARAÇ OBD-II / MOTOR TEŞHİSİ", 0xFF394653);
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(-1, dp(48));
        op.topMargin = dp(7);
        root.addView(obdButton, op);
        obdButton.setOnClickListener(v -> startActivity(new Intent(this, ObdDiagnosticsActivity.class)));

        screenReportButton = makeButton("RAPORU EKRANDA İNCELE", 0xFF245B73);
        screenReportButton.setEnabled(!latestReport.isEmpty());
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, dp(50));
        rp.topMargin = dp(8);
        root.addView(screenReportButton, rp);
        screenReportButton.setOnClickListener(v -> toggleReportView());

        exportReportButton = makeButton("RAPORU USB / DOSYAYA KAYDET", 0xFF315D75);
        exportReportButton.setEnabled(!latestReport.isEmpty());
        LinearLayout.LayoutParams exportParams = new LinearLayout.LayoutParams(-1, dp(46));
        exportParams.topMargin = dp(7);
        root.addView(exportReportButton, exportParams);
        exportReportButton.setOnClickListener(v -> exportReportToRemovableStorage());

        statusView = new TextView(this);
        statusView.setText("Hazır. Tam taramayı başlat; sonuçlar ekranda bölüm bölüm görüntülenecek.");
        statusView.setTextColor(0xFF62D6A5);
        statusView.setTextSize(14);
        statusView.setPadding(0, dp(12), 0, dp(8));
        root.addView(statusView, new LinearLayout.LayoutParams(-1, -2));

        pageNavigation = new LinearLayout(this);
        pageNavigation.setOrientation(LinearLayout.HORIZONTAL);
        pageNavigation.setGravity(Gravity.CENTER_VERTICAL);
        pageNavigation.setVisibility(View.GONE);

        previousPageButton = makeButton("ÖNCEKİ", 0xFF394653);
        pageNavigation.addView(previousPageButton, new LinearLayout.LayoutParams(0, dp(38), 1f));
        previousPageButton.setOnClickListener(v -> showReportPage(reportPageIndex - 1));

        pageCounter = new TextView(this);
        pageCounter.setText("SAYFA 0 / 0");
        pageCounter.setTextColor(0xFFFFFFFF);
        pageCounter.setGravity(Gravity.CENTER);
        pageCounter.setTextSize(13);
        pageNavigation.addView(pageCounter, new LinearLayout.LayoutParams(0, dp(38), 1f));

        nextPageButton = makeButton("SONRAKİ", 0xFF394653);
        pageNavigation.addView(nextPageButton, new LinearLayout.LayoutParams(0, dp(38), 1f));
        nextPageButton.setOnClickListener(v -> showReportPage(reportPageIndex + 1));
        LinearLayout.LayoutParams navParams = new LinearLayout.LayoutParams(-1, dp(40));
        navParams.topMargin = dp(3);
        root.addView(pageNavigation, navParams);

        ScrollView scroll = new ScrollView(this);
        resultView = new TextView(this);
        resultView.setText(latestSummary + "\n\nTarama tamamlandığında cihaz özeti burada gösterilir.");
        resultView.setTextColor(0xFFE3E7ED);
        resultView.setTextSize(13);
        resultView.setTextIsSelectable(true);
        resultView.setPadding(dp(10), dp(10), dp(10), dp(20));
        resultView.setBackgroundColor(0xFF191E25);
        scroll.addView(resultView);
        reportScrollView = scroll;
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, 0, 1f);
        sp.topMargin = dp(5);
        root.addView(scroll, sp);

        footView = new TextView(this);
        footView.setText("CANBUS canlı veri okuması, üretici servisi/protokolü veya uyumlu CAN adaptörü olmadan mümkün olmayabilir.");
        footView.setTextColor(0xFFFFC66D);
        footView.setTextSize(11);
        footView.setPadding(0, dp(8), 0, 0);
        root.addView(footView, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
    }

    private Button makeButton(String text, int color) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(13);
        b.setTextColor(0xFFFFFFFF);
        b.setAllCaps(false);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color));
        return b;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void startScan() {
        screenReportButton.setEnabled(false);
        viewingReport = false;
        pageNavigation.setVisibility(View.GONE);
        screenReportButton.setText("RAPORU EKRANDA İNCELE");
        scanButton.setEnabled(false);
        statusView.setText("Tarama sürüyor… Donanım, Android, uygulamalar, servisler ve CAN izleri inceleniyor.");
        resultView.setText("Tarama devam ediyor. Bu sırada multimedya ekranını kapatma.");
        executor.execute(() -> {
            String report;
            try {
                report = collectReport();
            } catch (Exception e) {
                report = "CAPTUR TEŞHİS RAPORU\nTarama sırasında beklenmeyen hata: " +
                        e.getClass().getSimpleName() + ": " + safe(e.getMessage());
            }
            final String completed = report;
            runOnUiThread(() -> {
                latestReport = completed;
                latestSummary = makeSummary(completed);
                reportPages.clear();
                reportPages.addAll(buildReportPages(completed));
                reportPageIndex = 0;
                viewingReport = false;
                setReportModeVisibility(false);
                pageNavigation.setVisibility(View.GONE);
                screenReportButton.setVisibility(View.VISIBLE);
                screenReportButton.setText("RAPORU EKRANDA İNCELE");
                screenReportButton.setEnabled(true);
                exportReportButton.setEnabled(true);
                resultView.setText(latestSummary);
                persistReportToCache();
                statusView.setText("Tarama tamamlandı. Raporu ekranda bölüm bölüm inceleyebilir, her sayfanın fotoğrafını çekebilirsin.");
                scanButton.setEnabled(true);
            });
        });
    }

    private String collectReport() {
        StringBuilder r = new StringBuilder(24000);
        String stamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(new Date());
        r.append("CAPTUR DERİN TEŞHİS RAPORU\n");
        r.append("Rapor zamanı: ").append(stamp).append("\n");
        r.append("Uygulama: Captur Derin Teşhis 1.2.1\n");
        r.append("Güvenlik modeli: salt-okunur; ECU/CAN komutu gönderilmez.\n");
        r.append("Kişisel tanımlayıcılar: seri numarası/IMEI/MAC gibi alanlar rapordan ayıklanır.\n\n");

        appendDevice(r);
        appendCpuMemory(r);
        appendDisplay(r);
        appendBattery(r);
        appendNetwork(r);
        appendBluetooth(r);
        appendUsb(r);
        appendSensors(r);
        appendSystemFeaturesAndLibraries(r);
        appendInputAndAudio(r);
        List<String> allPackages = appendPackages(r);
        appendSystemProperties(r);
        appendSystemServices(r);
        appendExtendedPassiveDiagnostics(r);
        appendDeviceNodes(r);
        appendCompatibility(r, allPackages);
        r.append("\\nARAÇ GENEL TEŞHİSİ: Standart EOBD/OBD-II okuması ayrı ekrandan ve yalnızca eşleştirilmiş uyumlu adaptör ile yapılır. ABS/airbag/BCM/şanzıman ve diğer ECU'lar için üreticiye özgü salt-okunur protokol veya uyumlu cihaz gerekir.\\n");
        return r.toString();
    }

    private void appendDevice(StringBuilder r) {
        section(r, "1. ANDROID / CİHAZ KİMLİĞİ");
        item(r, "Üretici", Build.MANUFACTURER);
        item(r, "Marka", Build.BRAND);
        item(r, "Model", Build.MODEL);
        item(r, "Cihaz kodu", Build.DEVICE);
        item(r, "Ürün", Build.PRODUCT);
        item(r, "Donanım", Build.HARDWARE);
        item(r, "Kart", Build.BOARD);
        item(r, "Bootloader", Build.BOOTLOADER);
        item(r, "Build ID", Build.ID);
        item(r, "Build display", Build.DISPLAY);
        item(r, "Build fingerprint", Build.FINGERPRINT);
        item(r, "Android sürümü", Build.VERSION.RELEASE);
        item(r, "API seviyesi", String.valueOf(Build.VERSION.SDK_INT));
        item(r, "Güvenlik yaması", Build.VERSION.SECURITY_PATCH);
        item(r, "Build türü", Build.TYPE + " / tags=" + Build.TAGS);
        item(r, "Desteklenen ABI", join(Build.SUPPORTED_ABIS));
        item(r, "32-bit ABI", join(Build.SUPPORTED_32_BIT_ABIS));
        item(r, "64-bit ABI", join(Build.SUPPORTED_64_BIT_ABIS));
        item(r, "Dil / bölge", Locale.getDefault().toLanguageTag());
        item(r, "Saat dilimi", java.util.TimeZone.getDefault().getID());
        item(r, "Android ID", "Gizlilik nedeniyle rapora alınmadı.");
    }

    private void appendCpuMemory(StringBuilder r) {
        section(r, "2. CPU / RAM / DEPOLAMA");
        item(r, "İşlemci çekirdeği (Runtime)", String.valueOf(Runtime.getRuntime().availableProcessors()));
        item(r, "Java VM", System.getProperty("java.vm.name") + " " + System.getProperty("java.vm.version"));
        item(r, "Uygulama heap üst sınırı", Runtime.getRuntime().maxMemory() / (1024 * 1024) + " MB");
        item(r, "/proc/cpuinfo", readFile("/proc/cpuinfo", 9000));
        item(r, "/proc/meminfo", readFile("/proc/meminfo", 3500));
        try {
            StatFs stat = new StatFs(Environment.getDataDirectory().getAbsolutePath());
            long total = stat.getBlockCountLong() * stat.getBlockSizeLong();
            long free = stat.getAvailableBlocksLong() * stat.getBlockSizeLong();
            item(r, "Dahili data alanı", formatBytes(total) + " toplam / " + formatBytes(free) + " boş");
        } catch (Exception e) {
            item(r, "Dahili data alanı", "Okunamadı: " + safe(e.getMessage()));
        }
        item(r, "Harici depolama durumu", Environment.getExternalStorageState());
    }

    private void appendDisplay(StringBuilder r) {
        section(r, "3. EKRAN");
        try {
            DisplayMetrics dm = new DisplayMetrics();
            Display display = getWindowManager().getDefaultDisplay();
            display.getRealMetrics(dm);
            item(r, "Piksel çözünürlük", dm.widthPixels + " x " + dm.heightPixels);
            item(r, "Yoğunluk", dm.densityDpi + " dpi (density " + dm.density + ")");
            item(r, "Yön", String.valueOf(display.getRotation()));
            if (Build.VERSION.SDK_INT >= 23) {
                item(r, "Yenileme hızı", display.getMode().getRefreshRate() + " Hz");
            }
            item(r, "Fiziksel yaklaşık boyut", String.format(Locale.US, "%.1f x %.1f inç",
                    dm.widthPixels / dm.xdpi, dm.heightPixels / dm.ydpi));
        } catch (Exception e) {
            item(r, "Ekran", "Okunamadı: " + safe(e.getMessage()));
        }
    }

    private void appendBattery(StringBuilder r) {
        section(r, "4. GÜÇ / BATARYA");
        try {
            android.content.Intent battery = registerReceiver(null,
                    new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (battery != null) {
                int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                int pct = (level >= 0 && scale > 0) ? (level * 100 / scale) : -1;
                item(r, "Seviye", pct < 0 ? "Bilinmiyor" : pct + "%");
                item(r, "Şarj durumu", battery.getIntExtra(BatteryManager.EXTRA_STATUS, -1));
                item(r, "Sağlık kodu", battery.getIntExtra(BatteryManager.EXTRA_HEALTH, -1));
                item(r, "Takılı güç kaynağı", battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1));
                item(r, "Sıcaklık", battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) / 10.0 + " °C");
                item(r, "Voltaj", battery.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) + " mV");
            } else item(r, "Batarya", "Sistem batarya bilgisi yayınlamıyor.");
        } catch (Exception e) {
            item(r, "Batarya", "Okunamadı: " + safe(e.getMessage()));
        }
    }

    private void appendNetwork(StringBuilder r) {
        section(r, "5. AĞ / BAĞLANTI");
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            Network n = cm == null ? null : cm.getActiveNetwork();
            NetworkCapabilities c = (cm == null || n == null) ? null : cm.getNetworkCapabilities(n);
            item(r, "Aktif ağ", c == null ? "Bağlı aktif ağ görünmüyor" : "Bağlantı var");
            if (c != null) {
                item(r, "Wi-Fi taşıyıcısı", c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI));
                item(r, "Mobil ağ taşıyıcısı", c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR));
                item(r, "Ethernet taşıyıcısı", c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET));
                item(r, "Bluetooth PAN", c.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH));
                item(r, "İnternet doğrulandı", c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED));
                item(r, "Downstream", c.getLinkDownstreamBandwidthKbps() + " Kbit/s");
                item(r, "Upstream", c.getLinkUpstreamBandwidthKbps() + " Kbit/s");
            }
            item(r, "Ağ kimlikleri", "SSID, IP, MAC ve BSSID gizlilik için rapora yazılmadı.");
        } catch (Exception e) {
            item(r, "Ağ", "Okunamadı: " + safe(e.getMessage()));
        }
    }

    @SuppressWarnings("MissingPermission")
    private void appendBluetooth(StringBuilder r) {
        section(r, "6. BLUETOOTH");
        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter == null) {
                item(r, "Bluetooth donanımı", "Adaptör bulunamadı");
                return;
            }
            item(r, "Adaptör", "Mevcut");
            item(r, "Açık mı?", adapter.isEnabled());
            if (Build.VERSION.SDK_INT >= 31 &&
                    checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                item(r, "Eşleşmiş cihazlar", "BLUETOOTH_CONNECT izni verilmedi.");
            } else {
                item(r, "Adaptör adı", safe(adapter.getName()));
                Set<BluetoothDevice> paired = adapter.getBondedDevices();
                item(r, "Eşleşmiş cihaz sayısı", paired == null ? "Bilinmiyor" : paired.size());
                if (paired != null) for (BluetoothDevice d : paired) {
                    try { r.append("  - ").append(safe(d.getName())).append("\n"); }
                    catch (SecurityException se) { r.append("  - Cihaz adı izinsiz okunamadı\n"); }
                }
            }
        } catch (SecurityException e) {
            item(r, "Bluetooth", "İzin gerekli: " + safe(e.getMessage()));
        } catch (Exception e) {
            item(r, "Bluetooth", "Okunamadı: " + safe(e.getMessage()));
        }
    }

    private void appendUsb(StringBuilder r) {
        section(r, "7. USB DONANIM ENVANTERİ");
        try {
            UsbManager manager = (UsbManager) getSystemService(Context.USB_SERVICE);
            if (manager == null) {
                item(r, "USB yöneticisi", "Sistem servisi bulunamadı");
                return;
            }
            Map<String, UsbDevice> devices = manager.getDeviceList();
            item(r, "Bağlı USB aygıt sayısı", devices.size());
            if (devices.isEmpty()) item(r, "USB", "Şu anda listelenen USB aygıtı yok. Bellek bağlıysa host üzerinden görünmüyor olabilir.");
            for (UsbDevice d : devices.values()) {
                r.append("  - ").append(d.getDeviceName())
                        .append(" VID=0x").append(Integer.toHexString(d.getVendorId()))
                        .append(" PID=0x").append(Integer.toHexString(d.getProductId()))
                        .append(" class=").append(d.getDeviceClass())
                        .append(" subclass=").append(d.getDeviceSubclass())
                        .append(" interfaces=").append(d.getInterfaceCount());
                if (Build.VERSION.SDK_INT >= 21) {
                    r.append(" manufacturer=").append(safe(d.getManufacturerName()));
                    r.append(" product=").append(safe(d.getProductName()));
                }
                r.append("\n");
            }
        } catch (Exception e) {
            item(r, "USB", "Okunamadı: " + safe(e.getMessage()));
        }
    }

    private void appendSensors(StringBuilder r) {
        section(r, "8. SENSÖRLER");
        try {
            SensorManager sm = (SensorManager) getSystemService(SENSOR_SERVICE);
            List<Sensor> sensors = sm == null ? Collections.emptyList() : sm.getSensorList(Sensor.TYPE_ALL);
            item(r, "Sensör sayısı", sensors.size());
            for (Sensor s : sensors) {
                r.append("  - ").append(s.getName())
                        .append(" | vendor=").append(s.getVendor())
                        .append(" | type=").append(s.getType())
                        .append(" | version=").append(s.getVersion())
                        .append(" | wakeup=").append(s.isWakeUpSensor())
                        .append(" | range=").append(s.getMaximumRange())
                        .append("\n");
            }
        } catch (Exception e) {
            item(r, "Sensörler", "Okunamadı: " + safe(e.getMessage()));
        }
    }

    private void appendSystemFeaturesAndLibraries(StringBuilder r) {
        section(r, "9. ANDROID DONANIM ÖZELLİKLERİ / PAYLAŞILAN KÜTÜPHANELER");
        try {
            PackageManager pm = getPackageManager();
            android.content.pm.FeatureInfo[] features = pm.getSystemAvailableFeatures();
            item(r, "Sistem özellikleri sayısı", features == null ? 0 : features.length);
            if (features != null) for (android.content.pm.FeatureInfo f : features) {
                r.append("  feature: ").append(f.name == null ? "(version feature)" : f.name)
                        .append(" version=").append(f.version).append("\n");
            }
            item(r, "Paylaşılan sistem kütüphaneleri", join(pm.getSystemSharedLibraryNames()));
        } catch (Exception e) { item(r, "Sistem özellikleri", "Okunamadı: " + safe(e.getMessage())); }
    }

    private void appendInputAndAudio(StringBuilder r) {
        section(r, "10. GİRİŞ AYGITLARI / SES DONANIMI");
        try {
            int[] ids = InputDevice.getDeviceIds();
            item(r, "Giriş aygıtı sayısı", ids.length);
            for (int id : ids) {
                InputDevice d = InputDevice.getDevice(id);
                if (d != null) r.append("  input: id=").append(id).append(" name=").append(d.getName())
                        .append(" descriptor=").append(d.getDescriptor())
                        .append(" keyboardType=").append(d.getKeyboardType())
                        .append(" sources=0x").append(Integer.toHexString(d.getSources())).append("\n");
            }
        } catch (Exception e) { item(r, "Giriş aygıtları", "Okunamadı: " + safe(e.getMessage())); }
        try {
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            if (am == null) { item(r, "Ses yöneticisi", "Bulunamadı"); return; }
            item(r, "Ses modu", am.getMode());
            item(r, "Müzik ses seviyesi", am.getStreamVolume(AudioManager.STREAM_MUSIC));
            item(r, "Müzik maksimum ses", am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            AudioDeviceInfo[] devices = am.getDevices(AudioManager.GET_DEVICES_INPUTS | AudioManager.GET_DEVICES_OUTPUTS);
            item(r, "Ses aygıtı sayısı", devices.length);
            for (AudioDeviceInfo d : devices) {
                r.append("  audio: id=").append(d.getId()).append(" product=").append(d.getProductName())
                        .append(" type=").append(d.getType()).append(" source=").append(d.isSource())
                        .append(" sink=").append(d.isSink()).append("\n");
            }
        } catch (Exception e) { item(r, "Ses donanımı", "Okunamadı: " + safe(e.getMessage())); }
    }

    private List<String> appendPackages(StringBuilder r) {
        section(r, "11. TÜM KURULU UYGULAMALAR / PROJE BAĞIMSIZ ENVANTER");
        List<String> names = new ArrayList<>();
        try {
            PackageManager pm = getPackageManager();
            int flags = PackageManager.GET_PERMISSIONS | PackageManager.GET_SERVICES |
                    PackageManager.GET_RECEIVERS | PackageManager.GET_PROVIDERS;
            List<PackageInfo> packages = pm.getInstalledPackages(flags);
            for (PackageInfo p : packages) if (p.packageName != null) names.add(p.packageName);
            Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
            item(r, "Görünen paket sayısı", names.size());
            r.append("Envanter tüm projeleri kapsar; MOLA/Tarmac dışındaki uygulamalar da dahildir.\n");
            for (PackageInfo p : packages) {
                if (p.packageName == null) continue;
                String label;
                try { label = String.valueOf(p.applicationInfo.loadLabel(pm)); }
                catch (Exception e) { label = "?"; }
                boolean system = p.applicationInfo != null &&
                        (p.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                r.append("  - ").append(p.packageName).append(" | ").append(label)
                        .append(" | version=").append(p.versionName)
                        .append(" | versionCode=").append(p.versionCode)
                        .append(" | targetSdk=").append(p.applicationInfo == null ? "?" : p.applicationInfo.targetSdkVersion)
                        .append(" | apkPath=").append(p.applicationInfo == null ? "?" : safe(p.applicationInfo.sourceDir))
                        .append(" | install=").append(p.firstInstallTime)
                        .append(" | update=").append(p.lastUpdateTime)
                        .append(" | ").append(system ? "SYSTEM" : "USER").append("\n");
                if (p.requestedPermissions != null && p.requestedPermissions.length > 0) {
                    r.append("      requestedPermissions: ").append(join(p.requestedPermissions)).append("\n");
                }
                if (p.services != null) for (android.content.pm.ServiceInfo service : p.services) {
                    r.append("      service: ").append(service.name).append(" exported=").append(service.exported).append("\n");
                }
                if (p.receivers != null) for (android.content.pm.ActivityInfo receiver : p.receivers) {
                    r.append("      receiver: ").append(receiver.name).append(" exported=").append(receiver.exported).append("\n");
                }
                if (p.providers != null) for (android.content.pm.ProviderInfo provider : p.providers) {
                    r.append("      provider: ").append(provider.name).append(" exported=").append(provider.exported)
                            .append(" authority=").append(provider.authority).append("\n");
                }
            }
        } catch (Exception e) {
            item(r, "Uygulama envanteri", "Okunamadı: " + safe(e.getMessage()));
        }
        r.append("\nAraç/CAN/MCU/OBD/MOLA/Tarmac sözcükleriyle eşleşen paket izleri (yalnızca isim eşleşmesi):\n");
        int matches = 0;
        for (String p : names) if (containsAny(p.toLowerCase(Locale.ROOT), CAN_WORDS)) {
            r.append("  * ").append(p).append("\n");
            matches++;
        }
        if (matches == 0) r.append("  Eşleşme yok; üretici bileşenleri farklı isimde olabilir.\n");
        return names;
    }

    private void appendSystemProperties(StringBuilder r) {
        section(r, "12. ANDROID / ÜRETİCİ SİSTEM ÖZELLİKLERİ");
        String props = runCommand(new String[]{"getprop"}, 30000);
        if (props.isEmpty()) {
            item(r, "getprop", "Komut kullanılamadı veya erişim yok.");
            return;
        }
        int count = 0;
        r.append("Gizlilik için seri no/IMEI/MAC/SSID/BSSID gibi tekilleştirici alanlar ayıklanır; kalan erişilebilir özellikler proje ayrımı olmadan listelenir.\n");
        for (String line : props.split("\\r?\\n")) {
            String low = line.toLowerCase(Locale.ROOT);
            if (low.contains("serialno") || low.contains("serial_number") || low.contains("serialnumber") ||
                    low.contains("imei") || low.contains("meid") || low.contains("macaddr") ||
                    low.contains(".mac") || low.contains("bt.address") || low.contains("bt_addr") ||
                    low.contains("wifi.ssid") || low.contains("bluetooth.address") ||
                    low.contains("bssid") || low.contains("device_unique") || low.contains("android_id")) continue;
            r.append(redactDiagnosticLine(line)).append("\n");
            if (containsAny(low, new String[]{"ro.product", "ro.build", "ro.board", "persist.sys",
                    "can", "mcu", "car", "vehicle", "xc_", "rn_", "bluetooth", "bt.", "audio", "ui", "uart"})) {
                r.append("  [ÖNCELİKLİ ÜNİTE/ARAÇ İZİ] ").append(redactDiagnosticLine(line)).append("\n");
            }
            count++;
        }
        item(r, "Listelenen güvenli sistem özelliği", count);
        if (count == 0) r.append("getprop çıktısı boş veya erişim kısıtlı.\n");
    }

    private void appendSystemServices(StringBuilder r) {
        section(r, "13. TÜM ANDROID SİSTEM SERVİSLERİ");
        String services = runCommand(new String[]{"dumpsys", "-l"}, 18000);
        if (services.isEmpty()) {
            item(r, "dumpsys -l", "Liste alınamadı (Android sürüm/izin kısıtı olabilir).");
            return;
        }
        String[] lines = services.split("\\r?\\n");
        item(r, "Android'in listelediği toplam servis", lines.length);
        r.append("TÜM GÖRÜNÜR SERVİSLER (proje adı ayrımı yapılmaz):\n");
        for (String line : lines) r.append("  - ").append(line.trim()).append("\n");
        r.append("\nAraç/CAN/MCU/USB/seri/radyo/OBD ile isim benzerliği olan servisler:\n");
        int count = 0;
        for (String line : lines) {
            String low = line.toLowerCase(Locale.ROOT);
            if (containsAny(low, new String[]{"car", "vehicle", "can", "mcu", "serial", "usb",
                    "bluetooth", "radio", "syu", "automotive", "input", "display", "ecu", "obd"})) {
                r.append("  * ").append(line.trim()).append("\n");
                count++;
            }
        }
        if (count == 0) r.append("İsim benzerliği yok; üretici servisi farklı adla kayıtlı olabilir.\n");
        r.append("Servis adının görünmesi erişim/çağrı yetkisi olduğu anlamına gelmez.\n");
    }


    /**
     * Extra passive snapshots inspired by the supplied head-unit shell report.
     * No shell is used, no settings are changed, and raw logcat is never placed in the report.
     */
    private void appendExtendedPassiveDiagnostics(StringBuilder r) {
        section(r, "14. EK PASİF SİSTEM KONTROLLERİ");

        String seLinux = runCommand(new String[]{"getenforce"}, 300);
        item(r, "SELinux durumu", cleanCommandOutput(seLinux, 300));

        String wmSize = runCommand(new String[]{"wm", "size"}, 500);
        String wmDensity = runCommand(new String[]{"wm", "density"}, 500);
        item(r, "Ekran boyutu (wm)", cleanCommandOutput(wmSize, 500));
        item(r, "Ekran yoğunluğu (wm)", cleanCommandOutput(wmDensity, 500));

        String home = runCommand(new String[]{"cmd", "package", "resolve-activity", "--brief",
                "-a", "android.intent.action.MAIN", "-c", "android.intent.category.HOME"}, 1200);
        item(r, "Varsayılan HOME/launcher çözümlemesi", cleanCommandOutput(home, 1200));

        appendFilteredCommand(r, "Window/display servis ayrıntıları",
                new String[]{"dumpsys", "window", "displays"},
                new String[]{"display", "rotation", "density", "resolution", "mfocusedapp", "mcurrentfocus"},
                3500, 35);

        appendFilteredCommand(r, "Çalışan Android servislerinde araç izleri",
                new String[]{"dumpsys", "activity", "services"},
                new String[]{"canbus", "can_bus", "vehicle", "carservice", "car_service", "mcu",
                        "uart", "serial", "steering", "wheel", "climate", "radio", "gear", "door",
                        "rn_", "xc_", "a2dp", "avrcp"},
                6500, 70);

        appendFilteredCommand(r, "Audio servisinde ses yönlendirme izleri",
                new String[]{"dumpsys", "audio"},
                new String[]{"a2dp", "avrcp", "bluetooth", "sco", "device", "route", "focus",
                        "strategy", "stream", "music", "volume", "car", "radio", "output", "input", "usb"},
                5000, 65);

        appendFilteredCommand(r, "Bluetooth servisinde profil/bağlantı izleri",
                new String[]{"dumpsys", "bluetooth_manager"},
                new String[]{"a2dp", "avrcp", "hfp", "hsp", "state", "enabled", "address", "bond",
                        "profile", "connected", "codec", "device"},
                4500, 55);

        // This is a short read-only snapshot. Android may deny log access to ordinary apps.
        // Only vehicle-related matching lines are retained, after identifier redaction.
        appendFilteredCommand(r, "Son sistem loglarında araçla ilişkili satırlar (filtrelenmiş)",
                new String[]{"logcat", "-d", "-t", "350", "-v", "time"},
                new String[]{"canbus", "can_bus", "vehicle", "carservice", "car_service", "mcu",
                        "uart", "tty", "xc_", "rn_", "steering", "wheel", "climate", "door",
                        "gear", "avrcp", "a2dp", "keyevent", "key_event", "radio", "ecu"},
                7000, 70);
        r.append("Not: Ham logcat kaydedilmez. Android READ_LOGS izni vermiyorsa bu bölüm erişilemez görünür.\n");
    }

    private void appendFilteredCommand(StringBuilder r, String label, String[] command,
                                       String[] filters, int maxChars, int maxLines) {
        String raw = runCommand(command, maxChars * 3);
        if (raw == null || raw.trim().isEmpty()) {
            item(r, label, "Komut çıktısı yok veya erişim kısıtlı.");
            return;
        }
        String lowerRaw = raw.toLowerCase(Locale.ROOT);
        if (lowerRaw.contains("komut zaman aşımına uğradı")) {
            item(r, label, "Komut güvenli zaman sınırını aştı; tarama bekletilmeden atlandı.");
            return;
        }
        if (lowerRaw.contains("permission denied") || lowerRaw.contains("not allowed")) {
            item(r, label, "Android izin vermedi; erişim atlanmıştır.");
            return;
        }
        StringBuilder selected = new StringBuilder();
        int hits = 0;
        for (String line : raw.split("\\r?\\n")) {
            String low = line.toLowerCase(Locale.ROOT);
            if (!containsAny(low, filters)) continue;
            if (hits >= maxLines || selected.length() >= maxChars) break;
            selected.append("  ").append(redactDiagnosticLine(line)).append("\n");
            hits++;
        }
        if (hits == 0) {
            item(r, label, "İlgili satır bulunamadı veya servis çıktısı erişime kapalı.");
        } else {
            item(r, label + " (eşleşen satır)", hits);
            r.append(selected);
        }
    }

    private String cleanCommandOutput(String value, int maxChars) {
        if (value == null || value.trim().isEmpty()) return "Komut kullanılamadı veya erişim yok.";
        String clean = redactDiagnosticLine(value.trim());
        return clean.length() > maxChars ? clean.substring(0, maxChars) + " …" : clean;
    }

    private String redactDiagnosticLine(String value) {
        if (value == null) return "";
        String clean = safe(value);
        clean = clean.replaceAll("(?i)\\b(?:[0-9a-f]{2}:){5}[0-9a-f]{2}\\b", "[MAC-REDACTED]");
        clean = clean.replaceAll("(?i)\\b(?:[0-9]{1,3}\\.){3}[0-9]{1,3}\\b", "[IP-REDACTED]");
        clean = clean.replaceAll("(?i)\\b[A-HJ-NPR-Z0-9]{17}\\b", "[VIN-REDACTED]");
        clean = clean.replaceAll("(?i)(serialno|serial_number|serialnumber|serial(?:number)?|imei|meid|android[_ .]?id|device[_ .]?id|token|password|passwd|wifi[_ .]?ssid|bssid|bluetooth[_ .]?address)\\s*[:=]\\s*[^\\s,;]+",
                "$1=[REDACTED]");
        return clean;
    }

    private void appendDevNodeAccess(StringBuilder r) {
        File dev = new File("/dev");
        File[] nodes = dev.listFiles();
        if (nodes == null) {
            item(r, "/dev düğüm izinleri", "Dizin okunamadı.");
            return;
        }
        int count = 0;
        for (File node : nodes) {
            String name = node.getName().toLowerCase(Locale.ROOT);
            if (!(name.startsWith("tty") || name.startsWith("can") ||
                    name.startsWith("mcu") || name.startsWith("serial"))) continue;
            if (count >= 60) {
                r.append("  … devamı sınır nedeniyle gösterilmedi.\n");
                break;
            }
            r.append("  ").append(node.getAbsolutePath())
                    .append(" | readable=").append(node.canRead())
                    .append(" | writable=").append(node.canWrite())
                    .append(" | exists=").append(node.exists()).append("\n");
            count++;
        }
        item(r, "/dev altında eşleşen düğüm", count);
        if (count == 0) r.append("  Eşleşen düğüm görünmüyor veya Android erişimi kısıtlıyor.\n");
    }

    private void appendDeviceNodes(StringBuilder r) {
        section(r, "15. SERİ PORT / CAN / USB SİSTEM DÜĞÜMLERİ");
        appendDirectoryMatches(r, "/dev", new String[]{"tty", "serial", "can", "usb", "mcu"});
        appendDevNodeAccess(r);
        appendDirectoryMatches(r, "/sys/class/tty", new String[]{""});
        appendDirectoryMatches(r, "/sys/bus/usb/devices", new String[]{""});
        appendDirectoryMatches(r, "/sys/class/net", new String[]{""});
        appendDirectoryMatches(r, "/sys/module", new String[]{"can", "serial", "uart", "usb", "vehicle", "car", "mcu", "gpio", "spi", "i2c"});
        appendDirectoryMatches(r, "/sys/bus/platform/devices", new String[]{"can", "serial", "uart", "usb", "vehicle", "car", "mcu", "gpio", "spi", "i2c"});
        appendDirectoryMatches(r, "/sys/bus/i2c/devices", new String[]{""});
        appendDirectoryMatches(r, "/sys/bus/spi/devices", new String[]{""});
        item(r, "/proc/tty/drivers", readFile("/proc/tty/drivers", 3000));
        item(r, "/proc/cmdline", readFile("/proc/cmdline", 3000));
        item(r, "/proc/interrupts", readFile("/proc/interrupts", 5000));
        item(r, "CPU online", readFile("/sys/devices/system/cpu/online", 500));
        item(r, "CPU max frequency", readFile("/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq", 500));
        r.append("ÖNEMLİ: Port adının görünmesi, CAN protokolünün bilindiği veya hatta güvenli biçimde erişilebildiği anlamına gelmez.\n");
    }

    private void appendDirectoryMatches(StringBuilder r, String path, String[] filters) {
        File dir = new File(path);
        File[] children = dir.listFiles();
        if (children == null) {
            item(r, path, "Erişim yok veya bulunamadı.");
            return;
        }
        List<String> found = new ArrayList<>();
        for (File f : children) {
            String name = f.getName();
            if (filters.length == 1 && filters[0].isEmpty()) found.add(name);
            else if (containsAny(name.toLowerCase(Locale.ROOT), filters)) found.add(name);
        }
        Collections.sort(found);
        item(r, path, found.isEmpty() ? "Eşleşen aygıt yok." : join(found));
    }

    private void appendCompatibility(StringBuilder r, List<String> packages) {
        section(r, "16. UYUMLULUK / TESPİT SONUÇLARI");
        int api = Build.VERSION.SDK_INT;
        check(r, "Android 13 beklentisi", api >= 33,
                "Canlı API=" + api + " / sürüm=" + Build.VERSION.RELEASE);
        boolean arm32 = false, arm64 = false;
        for (String abi : Build.SUPPORTED_ABIS) {
            if (abi.equals("armeabi-v7a")) arm32 = true;
            if (abi.equals("arm64-v8a")) arm64 = true;
        }
        check(r, "ARM32 desteği", arm32, join(Build.SUPPORTED_ABIS));
        check(r, "ARM64 desteği", arm64, join(Build.SUPPORTED_ABIS));
        check(r, "Herhangi bir proje için tam paket envanteri", !packages.isEmpty(),
                "MOLA, Tarmac, CarPlay ve başka tüm uygulamalar listelenir; ajan proje isminden bağımsızdır.");
        check(r, "Tarmac paketi (ek kontrol)", hasPackageLike(packages, "com.altair571.tarmac"),
                "Yalnızca ek kontrol; ajan Tarmac'a özel değildir.");
        check(r, "MOLA/Fermata paketi (ek kontrol)", hasPackageLike(packages, "fermata") ||
                hasPackageLike(packages, "mola"), "Yalnızca ek kontrol; ajan MOLA'ya özel değildir.");
        check(r, "CAN/araç adında uygulama izi", hasAnyPackage(packages, CAN_WORDS),
                "Bu yalnızca ad eşleşmesidir; gerçek CAN erişimi anlamına gelmez.");
        check(r, "Canlı CAN protokolü", false,
                "Bu ilk sürüm CAN veri çerçevesi almıyor; üretici CANBUS SDK/servisi veya uyumlu CAN adaptörü ve protokol gerekir.");

        r.append("\\nÖNCEDEN PAYLAŞILAN ÜNİTE REFERANSLARI (BU TARAMA İLE DOĞRULANMIŞ DEĞİLDİR):\\n");
        r.append("  - Ana ünite SoC bilgisi: UIS8141E\\n");
        r.append("  - MCU: XC_815_F15_GD15P32F32\\n");
        r.append("  - CANBUS etiketi/yazılımı: RN V1.04.102BYPS\\n");
        r.append("  - Beklenen ekran: 1280 x 720\\n");
        r.append("  - Beklenen RAM: 4 GB\\n");
        r.append("Bu değerler önceki kullanıcı paylaşımlarından eklenmiştir; bu raporun canlı keşif bulgusu gibi değerlendirilmemelidir.\\n");

        r.append("\\nSONUÇ / SONRAKİ TEKNİK ADIM:\\n");
        r.append("1) Bu rapor Android tarafındaki görünür donanım ve yazılım envanterini verir.\\n");
        r.append("2) CANBUS kutusunun gerçek modeli, MCU firmware'i ve araç sinyalleri için ilgili üretici uygulaması/servis API'si veya kutunun bağlantı/protokol bilgisi gerekir.\\n");
        r.append("3) CAN hattına yazma/komut gönderme yapılmamıştır. Güvenlik nedeniyle hiçbir ECU, klima, kapı, aydınlatma veya araç ayarı değiştirilmemiştir.\\n");
    }

    private void check(StringBuilder r, String label, boolean ok, String detail) {
        r.append(ok ? "[UYGUN / GÖRÜLDÜ] " : "[DOĞRULANAMADI / EKSİK] ")
                .append(label).append(" — ").append(detail).append("\n");
    }

    private boolean hasPackageLike(List<String> packages, String part) {
        for (String p : packages) if (p.toLowerCase(Locale.ROOT).contains(part.toLowerCase(Locale.ROOT))) return true;
        return false;
    }

    private boolean hasAnyPackage(List<String> packages, String[] words) {
        for (String p : packages) if (containsAny(p.toLowerCase(Locale.ROOT), words)) return true;
        return false;
    }

    private boolean persistReportToCache() {
        if (latestReport == null || latestReport.isEmpty()) return false;
        File temp = new File(getCacheDir(), "captur_latest_report.tmp");
        File target = new File(getCacheDir(), "captur_latest_report.txt");
        try (FileOutputStream out = new FileOutputStream(temp, false)) {
            out.write(latestReport.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            out.flush();
            out.getFD().sync();
            if (target.exists() && !target.delete()) throw new IllegalStateException("Eski rapor önbelleği silinemedi.");
            if (!temp.renameTo(target)) throw new IllegalStateException("Rapor önbelleğe taşınamadı.");
            cachedReportFile = target;
            return true;
        } catch (Exception e) {
            if (temp.exists()) temp.delete();
            Toast.makeText(this, "Rapor önbelleğe yazılamadı: " + safe(e.getMessage()), Toast.LENGTH_LONG).show();
            return false;
        }
    }

    private void appendReportPage(List<String> pages, String sectionTitle,
                                  int partNumber, StringBuilder body) {
        if (body.length() == 0) return;
        String heading = "BÖLÜM: " + sectionTitle;
        if (partNumber > 1) heading += "  •  DEVAM " + partNumber;
        pages.add(heading + "\n\n" + body.toString().trim());
    }

    private List<String> buildReportPages(String report) {
        List<String> pages = new ArrayList<>();
        if (report == null || report.isEmpty()) return pages;

        final String separator = "==================================================";
        final int maxLines = 18;
        final int maxChars = 1350;
        String sectionTitle = "GENEL";
        StringBuilder body = new StringBuilder();
        int lineCount = 0;
        int partNumber = 1;
        // 0 = normal text, 1 = next line is a section heading, 2 = wait for closing divider.
        int sectionMarkerState = 0;

        String[] lines = report.replace("\r", "").split("\n", -1);
        for (String line : lines) {
            if (line.trim().equals(separator)) {
                if (sectionMarkerState == 0) sectionMarkerState = 1;
                else if (sectionMarkerState == 2) sectionMarkerState = 0;
                continue;
            }

            if (sectionMarkerState == 1) {
                appendReportPage(pages, sectionTitle, partNumber, body);
                body.setLength(0);
                lineCount = 0;
                sectionTitle = line.trim().isEmpty() ? "ADSIZ BÖLÜM" : line.trim();
                partNumber = 1;
                sectionMarkerState = 2;
                continue;
            }

            if (line.length() > maxChars) {
                appendReportPage(pages, sectionTitle, partNumber, body);
                body.setLength(0);
                lineCount = 0;
                partNumber++;
                for (int offset = 0; offset < line.length(); offset += 900) {
                    body.append(line, offset, Math.min(line.length(), offset + 900));
                    appendReportPage(pages, sectionTitle, partNumber, body);
                    body.setLength(0);
                    partNumber++;
                }
                continue;
            }

            if (lineCount >= maxLines ||
                    (body.length() > 0 && body.length() + line.length() + 1 > maxChars)) {
                appendReportPage(pages, sectionTitle, partNumber, body);
                body.setLength(0);
                lineCount = 0;
                partNumber++;
            }
            if (body.length() > 0) body.append('\n');
            body.append(line);
            lineCount++;
        }

        appendReportPage(pages, sectionTitle, partNumber, body);
        return pages;
    }


    /**
     * Prefer SAF. Older head units may omit DocumentsUI; on API 26-28 request
     * legacy removable-storage permission before attempting direct USB paths.
     */
    private void exportReportToRemovableStorage() {
        if (latestReport == null || latestReport.isEmpty()) {
            Toast.makeText(this, "Önce tam taramayı tamamla.", Toast.LENGTH_LONG).show();
            return;
        }

        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        picker.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
        statusView.setText("Android klasör seçicisi açılıyor. USB belleği (USB2) ve hedef klasörü seç.");
        exportReportButton.setEnabled(false);
        try {
            startActivityForResult(picker, REQUEST_USB_TREE);
        } catch (ActivityNotFoundException e) {
            handlePickerUnavailable(e);
        } catch (Exception e) {
            handlePickerUnavailable(e);
        }
    }

    private void handlePickerUnavailable(Exception error) {
        pickerLaunchFailure = error.getClass().getSimpleName() + ": " + safe(error.getMessage());
        if (Build.VERSION.SDK_INT >= 29) {
            exportReportButton.setEnabled(true);
            statusView.setText("Android klasör seçicisi açılamadı (" + pickerLaunchFailure
                    + "). Bu Android sürümünde eski doğrudan USB yazma izni desteklenmiyor; rapor kaydedilmedi.");
            Toast.makeText(this, "USB klasör seçicisi bulunamadı. Rapor kaydedilmedi.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            statusView.setText("Klasör seçicisi açılamadı (" + pickerLaunchFailure
                    + "). USB'ye yazmak için depolama izni isteniyor.");
            requestPermissions(new String[]{
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
            }, REQUEST_STORAGE);
            return;
        }

        exportReportButton.setEnabled(false);
        statusView.setText("Klasör seçicisi açılamadı. Depolama izni mevcut; USB yazma testi yapılıyor…");
        exportReportDirectPathFallback();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_USB_TREE) return;

        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            exportReportButton.setEnabled(true);
            statusView.setText("USB klasör seçimi iptal edildi; rapor hiçbir yere kaydedilmedi.");
            return;
        }

        Uri treeUri = data.getData();
        if ((data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0) {
            try {
                getContentResolver().takePersistableUriPermission(
                        treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (SecurityException ignored) {
                // Some head-unit document providers grant temporary access only.
            }
        }
        if ((data.getFlags() & Intent.FLAG_GRANT_WRITE_URI_PERMISSION) != 0) {
            try {
                getContentResolver().takePersistableUriPermission(
                        treeUri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            } catch (SecurityException ignored) {
                // The immediate write is still attempted and verified below.
            }
        }

        final String reportToSave = latestReport;
        exportReportButton.setEnabled(false);
        statusView.setText("Seçilen USB klasörüne rapor yazılıyor ve geri okunarak doğrulanıyor…");
        executor.execute(() -> {
            String savedLocation = null;
            String failure = null;
            try {
                savedLocation = writeReportWithSaf(treeUri, reportToSave);
            } catch (Exception e) {
                failure = e.getClass().getSimpleName() + ": " + safe(e.getMessage());
            }

            final String resultLocation = savedLocation;
            final String error = failure;
            runOnUiThread(() -> {
                exportReportButton.setEnabled(true);
                if (error != null) {
                    statusView.setText("SEÇİLEN KLASÖRE KAYIT BAŞARISIZ: " + error);
                    Toast.makeText(this, "USB'ye kaydedilemedi. " + error, Toast.LENGTH_LONG).show();
                } else {
                    statusView.setText("SEÇİLEN KLASÖRE KAYDEDİLDİ VE GERİ OKUNARAK DOĞRULANDI: "
                            + resultLocation);
                    Toast.makeText(this, "Rapor seçilen USB klasörüne kaydedildi ve doğrulandı.",
                            Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private String writeReportWithSaf(Uri treeUri, String report) throws Exception {
        String treeDocumentId = DocumentsContract.getTreeDocumentId(treeUri);
        Uri rootDocumentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocumentId);
        Uri reportDirectory = findOrCreateReportDirectory(treeUri, treeDocumentId, rootDocumentUri);

        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        String fileName = "Captur-Derin-Teshis-" + stamp + ".txt";
        Uri fileUri = DocumentsContract.createDocument(
                getContentResolver(), reportDirectory, "text/plain", fileName);
        if (fileUri == null) throw new IOException("Belge sağlayıcısı rapor dosyasını oluşturmadı.");

        byte[] expectedBytes = report.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        try (OutputStream out = getContentResolver().openOutputStream(fileUri, "wt")) {
            if (out == null) throw new IOException("USB dosya akışı açılamadı.");
            out.write(expectedBytes);
            out.flush();
        }

        MessageDigest actualDigest = MessageDigest.getInstance("SHA-256");
        long actualLength = 0;
        try (InputStream in = getContentResolver().openInputStream(fileUri)) {
            if (in == null) throw new IOException("Kaydedilen dosya tekrar açılamadı.");
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                actualDigest.update(buffer, 0, read);
                actualLength += read;
            }
        }

        byte[] expectedDigest = MessageDigest.getInstance("SHA-256").digest(expectedBytes);
        if (actualLength != expectedBytes.length
                || !MessageDigest.isEqual(expectedDigest, actualDigest.digest())) {
            try { DocumentsContract.deleteDocument(getContentResolver(), fileUri); }
            catch (Exception ignored) { }
            throw new IOException("Dosya yazıldı ancak geri okuma doğrulaması başarısız oldu.");
        }

        String selectedFolder = readDocumentDisplayName(rootDocumentUri);
        String relativeFolder = reportDirectory.equals(rootDocumentUri)
                ? selectedFolder
                : selectedFolder + "/Captur-Raporlar";
        return relativeFolder + "/" + fileName + " (" + actualLength + " bayt)";
    }

    private Uri findOrCreateReportDirectory(Uri treeUri, String rootDocumentId,
                                            Uri rootDocumentUri) throws Exception {
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, rootDocumentId);
        try (Cursor cursor = getContentResolver().query(
                childrenUri,
                new String[]{
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE
                },
                null, null, null)) {
            if (cursor != null) {
                int idColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID);
                int nameColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME);
                int typeColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE);
                while (cursor.moveToNext()) {
                    String name = nameColumn >= 0 ? cursor.getString(nameColumn) : "";
                    String mime = typeColumn >= 0 ? cursor.getString(typeColumn) : "";
                    if ("Captur-Raporlar".equals(name)
                            && DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)
                            && idColumn >= 0) {
                        String childId = cursor.getString(idColumn);
                        return DocumentsContract.buildDocumentUriUsingTree(treeUri, childId);
                    }
                }
            }
        } catch (Exception ignored) {
            // Listing children is optional; try to create the folder, then use the selected folder.
        }

        try {
            Uri created = DocumentsContract.createDocument(
                    getContentResolver(), rootDocumentUri,
                    DocumentsContract.Document.MIME_TYPE_DIR, "Captur-Raporlar");
            return created != null ? created : rootDocumentUri;
        } catch (Exception ignored) {
            // Some OEM providers permit file creation but not subfolder creation.
            return rootDocumentUri;
        }
    }

    private String readDocumentDisplayName(Uri documentUri) {
        try (Cursor cursor = getContentResolver().query(
                documentUri,
                new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},
                null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int column = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME);
                if (column >= 0) {
                    String name = cursor.getString(column);
                    if (name != null && !name.trim().isEmpty()) return name;
                }
            }
        } catch (Exception ignored) { }
        return "Seçilen klasör";
    }

    /**
     * Last-resort compatibility path for head units that do not provide an
     * ACTION_OPEN_DOCUMENT_TREE activity. This never writes to internal storage.
     */
    private void exportReportDirectPathFallback() {
        executor.execute(() -> {
            File savedFile = null;
            String failure = null;
            try {
                List<File> roots = new ArrayList<>();
                File storageRoot = new File("/storage");
                File[] storageChildren = storageRoot.listFiles();
                if (storageChildren != null) {
                    for (File child : storageChildren) {
                        String name = child.getName();
                        if (child.isDirectory() && !"emulated".equalsIgnoreCase(name)
                                && !"self".equalsIgnoreCase(name)) roots.add(child);
                    }
                }

                File[] appExternalDirs = getExternalFilesDirs(Environment.DIRECTORY_DOCUMENTS);
                if (appExternalDirs != null) {
                    for (File appDir : appExternalDirs) {
                        if (appDir == null) continue;
                        try {
                            if (Environment.isExternalStorageRemovable(appDir)) {
                                File volumeRoot = appDir;
                                String absolute = appDir.getAbsolutePath();
                                int markerAt = absolute.indexOf("/Android/data/");
                                if (markerAt > 0) volumeRoot = new File(absolute.substring(0, markerAt));
                                if (!roots.contains(volumeRoot)) roots.add(volumeRoot);
                            }
                        } catch (Exception ignored) { }
                    }
                }

                byte[] bytes = latestReport.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                List<String> attempted = new ArrayList<>();
                for (File root : roots) {
                    if (!Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState(root))) {
                        attempted.add(root.getAbsolutePath() + " (mounted değil)");
                        continue;
                    }
                    File reportDir = new File(root, "Captur-Raporlar");
                    if (!reportDir.exists() && !reportDir.mkdirs()) {
                        attempted.add(root.getAbsolutePath() + " (klasör oluşturulamadı)");
                        continue;
                    }
                    File probe = new File(reportDir, ".captur_write_test.tmp");
                    try (FileOutputStream test = new FileOutputStream(probe, false)) {
                        test.write(0x43);
                        test.flush();
                        test.getFD().sync();
                    } catch (Exception denied) {
                        attempted.add(root.getAbsolutePath() + " (" + denied.getClass().getSimpleName()
                                + ": " + safe(denied.getMessage()) + ")");
                        if (probe.exists()) probe.delete();
                        continue;
                    }
                    if (!probe.delete()) probe.deleteOnExit();

                    String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
                    File target = new File(reportDir, "Captur-Derin-Teshis-" + stamp + ".txt");
                    File temp = new File(reportDir, target.getName() + ".tmp");
                    try (FileOutputStream out = new FileOutputStream(temp, false)) {
                        out.write(bytes);
                        out.flush();
                        out.getFD().sync();
                    }
                    if (!temp.renameTo(target)) {
                        temp.delete();
                        attempted.add(root.getAbsolutePath() + " (geçici dosya yeniden adlandırılamadı)");
                        continue;
                    }
                    if (!target.isFile() || target.length() != bytes.length) {
                        target.delete();
                        attempted.add(root.getAbsolutePath() + " (dosya boyutu doğrulanamadı)");
                        continue;
                    }
                    savedFile = target;
                    break;
                }
                if (savedFile == null) {
                    failure = roots.isEmpty()
                            ? "USB depolama yolu bulunamadı. /storage altında takılı USB görünmüyor."
                            : "USB bulundu ancak yazma doğrulanamadı. Denenen yollar: " + join(attempted);
                    if (!pickerLaunchFailure.isEmpty()) {
                        failure = "Klasör seçicisi açılamadı (" + pickerLaunchFailure + "). " + failure;
                    }
                }
            } catch (Exception e) {
                failure = e.getClass().getSimpleName() + ": " + safe(e.getMessage());
            }

            final File resultFile = savedFile;
            final String error = failure;
            runOnUiThread(() -> {
                exportReportButton.setEnabled(true);
                if (error != null) {
                    statusView.setText("USB KAYDI BAŞARISIZ: " + error);
                    Toast.makeText(this, "USB'ye kaydedilemedi. " + error, Toast.LENGTH_LONG).show();
                } else {
                    statusView.setText("USB'YE KAYDEDİLDİ VE BOYUTU DOĞRULANDI: "
                            + resultFile.getAbsolutePath() + " (" + resultFile.length() + " bayt)");
                    Toast.makeText(this, "Rapor USB belleğe kaydedildi ve doğrulandı.",
                            Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private void toggleReportView() {
        if (latestReport == null || latestReport.isEmpty()) return;
        if (viewingReport) {
            viewingReport = false;
            setReportModeVisibility(false);
            pageNavigation.setVisibility(View.GONE);
            screenReportButton.setText("RAPORU EKRANDA İNCELE");
            resultView.setText(latestSummary);
            statusView.setText("Özet görünümü. Tam rapor için ekrandaki rapor düğmesine bas.");
            reportScrollView.post(() -> reportScrollView.scrollTo(0, 0));
            return;
        }
        if (reportPages.isEmpty()) reportPages.addAll(buildReportPages(latestReport));
        if (reportPages.isEmpty()) {
            Toast.makeText(this, "Gösterilecek rapor sayfası bulunamadı.", Toast.LENGTH_LONG).show();
            return;
        }
        viewingReport = true;
        setReportModeVisibility(true);
        reportPageIndex = 0;
        pageNavigation.setVisibility(View.VISIBLE);
        screenReportButton.setText("ÖZETE DÖN");
        showReportPage(0);
    }

    private void setReportModeVisibility(boolean reportMode) {
        int normal = reportMode ? View.GONE : View.VISIBLE;
        scanButton.setVisibility(normal);
        obdButton.setVisibility(normal);
        footView.setVisibility(normal);
        screenReportButton.setVisibility(View.VISIBLE);
    }

    private void showReportPage(int pageIndex) {
        if (reportPages.isEmpty()) return;
        reportPageIndex = Math.max(0, Math.min(pageIndex, reportPages.size() - 1));
        pageCounter.setText("SAYFA " + (reportPageIndex + 1) + " / " + reportPages.size());
        previousPageButton.setEnabled(reportPageIndex > 0);
        nextPageButton.setEnabled(reportPageIndex < reportPages.size() - 1);
        resultView.setText("CAPTUR TEŞHİS RAPORU  •  SAYFA " +
                (reportPageIndex + 1) + " / " + reportPages.size() + "\n\n" +
                reportPages.get(reportPageIndex) +
                "\n\n--- Fotoğrafını çektiysen SONRAKİ düğmesine bas. ---");
        statusView.setText("Tam rapor ekranda. Sayfa " + (reportPageIndex + 1) + " / " +
                reportPages.size() + ". Her sayfanın fotoğrafını çekip gönderebilirsin.");
        reportScrollView.post(() -> reportScrollView.scrollTo(0, 0));
    }

    private String makeSummary(String report) {
        StringBuilder s = new StringBuilder();
        s.append("TARAMA TAMAMLANDI\n\n");
        s.append("Cihaz: ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL).append("\n");
        s.append("Android: ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        s.append("İşlemci mimarisi: ").append(join(Build.SUPPORTED_ABIS)).append("\n");
        s.append("Ekran: ").append(getResources().getDisplayMetrics().widthPixels)
                .append(" x ").append(getResources().getDisplayMetrics().heightPixels).append("\n\n");
        s.append("Rapor bölümleri: Android, CPU/RAM, depolama, ekran, güç, ağ, Bluetooth, USB, sensörler, uygulamalar, servisler, sistem özellikleri ve CAN izleri.\n\n");
        s.append("CANBUS: Servis/port/paket izleri araştırılır; gerçek CAN çerçevesi için üretici arayüzü veya CAN adaptörü gerekir.\n\n");
        s.append("Rapor uzunluğu: ").append(report.length()).append(" karakter.\n");
        s.append("Raporu ekranda bölüm bölüm inceleyebilirsin. Sayfa düğmeleriyle ilerle; istenen sayfaların fotoğrafını çekip sohbete gönder.");
        return s.toString();
    }

    private String runCommand(String[] command, int maxChars) {
        Process process = null;
        File outputFile = null;
        try {
            // Redirect to private cache file to prevent a full pipe from blocking dumpsys/logcat.
            outputFile = File.createTempFile("captur_diag_", ".txt", getCacheDir());
            process = new ProcessBuilder(command).redirectErrorStream(true)
                    .redirectOutput(outputFile).start();
            boolean done = process.waitFor(4, TimeUnit.SECONDS);
            if (!done) {
                process.destroyForcibly();
                process.waitFor(1, TimeUnit.SECONDS);
                return "Komut zaman aşımına uğradı.";
            }
            StringBuilder out = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(outputFile)))) {
                char[] buffer = new char[1024];
                int read;
                while ((read = br.read(buffer)) != -1 && out.length() < maxChars) {
                    int keep = Math.min(read, maxChars - out.length());
                    out.append(buffer, 0, keep);
                }
            }
            return out.toString();
        } catch (Exception e) {
            if (process != null) process.destroyForcibly();
            return "";
        } finally {
            if (outputFile != null && outputFile.exists()) outputFile.delete();
        }
    }

    private String readFile(String path, int maxChars) {
        File f = new File(path);
        if (!f.exists() || !f.canRead()) return "Erişim yok veya dosya bulunamadı.";
        StringBuilder out = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(f)))) {
            String line;
            while ((line = br.readLine()) != null && out.length() < maxChars) out.append(line).append("\n");
            return out.toString();
        } catch (Exception e) {
            return "Okunamadı: " + safe(e.getMessage());
        }
    }

    private void section(StringBuilder r, String title) {
        r.append("\n==================================================\n")
                .append(title).append("\n==================================================\n");
    }

    private void item(StringBuilder r, String name, Object value) {
        r.append(name).append(": ").append(value == null ? "bilinmiyor" : value).append("\n");
    }

    private String formatBytes(long bytes) {
        return String.format(Locale.US, "%.2f GB", bytes / 1073741824.0);
    }

    private String join(String[] values) {
        if (values == null || values.length == 0) return "bilinmiyor";
        StringBuilder b = new StringBuilder();
        for (String v : values) {
            if (b.length() > 0) b.append(", ");
            b.append(v);
        }
        return b.toString();
    }

    private String join(List<String> values) {
        if (values == null || values.isEmpty()) return "yok";
        StringBuilder b = new StringBuilder();
        for (String v : values) {
            if (b.length() > 0) b.append(", ");
            b.append(v);
        }
        return b.toString();
    }

    private boolean containsAny(String value, String[] words) {
        for (String word : words) if (value.contains(word)) return true;
        return false;
    }

    private String safe(String value) {
        if (value == null || value.trim().isEmpty()) return "boş / erişilemiyor";
        return value.replaceAll("[\\r\\n]+", " ").trim();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_BT) {
            statusView.setText(grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED
                    ? "Bluetooth izni verildi. Tam taramayı başlatabilirsin."
                    : "Bluetooth izni verilmedi. Diğer teşhis bölümleri yine taranabilir.");
            return;
        }

        if (requestCode == REQUEST_STORAGE) {
            boolean granted = Build.VERSION.SDK_INT < 23
                    || checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    == PackageManager.PERMISSION_GRANTED;
            if (granted) {
                exportReportButton.setEnabled(false);
                statusView.setText("Depolama izni verildi. USB yazma testi yapılıyor…");
                exportReportDirectPathFallback();
            } else {
                exportReportButton.setEnabled(true);
                statusView.setText("Depolama izni verilmedi. USB'ye hiçbir dosya yazılmadı.");
                Toast.makeText(this, "USB kaydı için depolama izni gerekli.", Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
