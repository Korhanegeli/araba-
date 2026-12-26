package com.korhanegeli.capturdiagnostic;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ObdDiagnosticsActivity extends Activity {
    private static final int REQUEST_BT_CONNECT = 8101;
    private static final UUID SPP_UUID =
            UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    // Only standard read services are allowed. No clear, control, coding, reset or routine commands.
    private static final String[] READ_ONLY_REQUESTS = {
            "0100", "0120", "0140", "0160", "0180",
            "0101", "0104", "0105", "0106", "0107", "0108", "0109",
            "010A", "010B", "010C", "010D", "010E", "010F", "0110",
            "0111", "0112", "0113", "0114", "0115", "011C", "011F",
            "0121", "012F", "0131", "0142", "0143", "0146", "0149",
            "014A", "014C", "015C", "015E",
            "020000", "020100", "020500", "020C00", "020D00",
            "03", "06", "07", "0902", "0904", "0906", "0A"
    };

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private TextView output;
    private TextView status;
    private Button connectButton;
    private Button scanButton;
    private BluetoothSocket socket;
    private InputStream input;
    private OutputStream stream;
    private String report = "";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        makeUi();
        ensureBluetoothPermission();
    }

    private void makeUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(18, 14, 18, 14);
        root.setBackgroundColor(0xFF101216);

        TextView title = new TextView(this);
        title.setText("CAPTUR / ARAÇ OBD TEŞHİSİ");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(22);
        root.addView(title, new LinearLayout.LayoutParams(-1, 48));

        TextView warning = new TextView(this);
        warning.setText("Yalnızca standart OBD bilgi okuma. Kod silme, ECU ayarı, kodlama veya aktüatör testi yok.");
        warning.setTextColor(0xFFFFC66D);
        warning.setTextSize(13);
        root.addView(warning, new LinearLayout.LayoutParams(-1, -2));

        connectButton = button("EŞLEŞTİRİLMİŞ OBD ADAPTÖRÜNÜ SEÇ", 0xFF394653);
        root.addView(connectButton, new LinearLayout.LayoutParams(-1, 48));
        connectButton.setOnClickListener(v -> chooseAdapter());

        scanButton = button("SADECE OKUMA TARAMASINI BAŞLAT", 0xFFB3262D);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, 48);
        bp.topMargin = 8;
        root.addView(scanButton, bp);
        scanButton.setEnabled(false);
        scanButton.setOnClickListener(v -> runScan());

        status = new TextView(this);
        status.setText("OBD-II Bluetooth Classic ELM327 tipi adaptör gerekir. Önce Android Bluetooth ayarlarından adaptörü eşleştir.");
        status.setTextColor(0xFF62D6A5);
        status.setTextSize(13);
        status.setPadding(0, 10, 0, 10);
        root.addView(status, new LinearLayout.LayoutParams(-1, -2));

        ScrollView scroll = new ScrollView(this);
        output = new TextView(this);
        output.setText("Bu bölüm aracın OBD soketine takılan adaptör üzerinden erişilebilen motor/emisyon verilerini okumak içindir. Adaptör bağlı olmadan yalnızca multimedya envanteri alınabilir.");
        output.setTextColor(0xFFE3E7ED);
        output.setTextSize(13);
        output.setTextIsSelectable(true);
        output.setPadding(12, 12, 12, 20);
        output.setBackgroundColor(0xFF191E25);
        scroll.addView(output);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, 0, 1f);
        sp.topMargin = 8;
        root.addView(scroll, sp);

        Button back = button("ANA TEŞHİSE DÖN", 0xFF303843);
        root.addView(back, new LinearLayout.LayoutParams(-1, 44));
        back.setOnClickListener(v -> finish());
        setContentView(root);
    }

    private Button button(String text, int color) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(0xFFFFFFFF);
        b.setTextSize(12);
        b.setAllCaps(false);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color));
        return b;
    }

    private void ensureBluetoothPermission() {
        if (Build.VERSION.SDK_INT >= 31 &&
                checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, REQUEST_BT_CONNECT);
        }
    }

    @SuppressWarnings("MissingPermission")
    private void chooseAdapter() {
        if (Build.VERSION.SDK_INT >= 31 &&
                checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            ensureBluetoothPermission();
            return;
        }
        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter == null || !adapter.isEnabled()) {
                status.setText("Bluetooth kapalı veya bu cihazda Bluetooth adaptörü yok.");
                return;
            }
            Set<BluetoothDevice> bonded = adapter.getBondedDevices();
            List<BluetoothDevice> choices = new ArrayList<>();
            List<String> labels = new ArrayList<>();
            for (BluetoothDevice d : bonded) {
                choices.add(d);
                labels.add(d.getName() + "  (" + d.getAddress() + ")");
            }
            if (choices.isEmpty()) {
                status.setText("Eşleştirilmiş cihaz yok. Android Bluetooth ayarlarından ELM327/OBD adaptörünü eşleştir, sonra buraya dön.");
                return;
            }
            new android.app.AlertDialog.Builder(this)
                    .setTitle("OBD adaptörünü seç")
                    .setItems(labels.toArray(new String[0]), (dialog, which) -> connect(choices.get(which)))
                    .setNegativeButton("İptal", null)
                    .show();
        } catch (SecurityException e) {
            status.setText("Bluetooth izni gerekli: " + e.getMessage());
        } catch (Exception e) {
            status.setText("Bluetooth cihazları listelenemedi: " + e.getMessage());
        }
    }

    @SuppressWarnings("MissingPermission")
    private void connect(BluetoothDevice device) {
        connectButton.setEnabled(false);
        status.setText("OBD adaptörüne bağlanılıyor: " + device.getName());
        worker.execute(() -> {
            closeConnection();
            try {
                BluetoothSocket candidate = device.createRfcommSocketToServiceRecord(SPP_UUID);
                candidate.connect();
                socket = candidate;
                input = candidate.getInputStream();
                stream = candidate.getOutputStream();
                String reset = sendAdapterCommand("ATZ", 4500);
                sendAdapterCommand("ATE0", 1500);
                sendAdapterCommand("ATL0", 1200);
                sendAdapterCommand("ATS0", 1200);
                sendAdapterCommand("ATH0", 1200);
                sendAdapterCommand("ATSP0", 1500);
                final String banner = reset;
                runOnUiThread(() -> {
                    status.setText("Adaptör bağlandı. Araç iletişimini kontrol etmek için salt-okunur tarama başlat.");
                    output.setText("ELM adaptör yanıtı:\n" + banner);
                    scanButton.setEnabled(true);
                    connectButton.setEnabled(true);
                });
            } catch (Exception e) {
                closeConnection();
                runOnUiThread(() -> {
                    status.setText("Bağlantı kurulamadı: " + e.getClass().getSimpleName() + " / " + e.getMessage());
                    output.setText("Adaptörün Bluetooth Classic SPP desteklediğini ve önceden eşleştirildiğini kontrol et. BLE-only adaptörler bu ilk sürümde desteklenmez.");
                    connectButton.setEnabled(true);
                    scanButton.setEnabled(false);
                });
            }
        });
    }

    private void runScan() {
        if (socket == null || !socket.isConnected()) {
            status.setText("Önce OBD adaptörüne bağlan.");
            scanButton.setEnabled(false);
            return;
        }
        scanButton.setEnabled(false);
        connectButton.setEnabled(false);
        status.setText("Araçtan yalnızca standart teşhis bilgileri okunuyor. Kontak açık olmalı; motoru çalıştırman gerekmez.");
        worker.execute(() -> {
            StringBuilder r = new StringBuilder();
            r.append("CAPTUR — SADECE OKUMA OBD RAPORU\n");
            r.append("Adaptör: ELM327 uyumlu Bluetooth Classic SPP\n");
            r.append("Güvenlik: yalnızca onaylı okuma servisleri kullanıldı.\n");
            r.append("Arıza kodu silme, sistem kontrolü, adaptasyon, kodlama veya aktüatör komutu gönderilmedi.\n\n");
            String protocol = sendAdapterCommand("ATDP", 2000);
            r.append("ELM protokol tespiti: ").append(protocol).append("\n");
            r.append("\n--- Araç iletişimi / desteklenen PID haritası ---\n");
            for (String cmd : new String[]{"0100", "0120", "0140", "0160", "0180"}) {
                r.append(cmd).append(" => ").append(describeResponse(cmd, sendVehicleRead(cmd))).append("\n");
            }
            r.append("\n--- Güncel motor verileri (Mode 01) ---\n");
            for (String cmd : new String[]{
                    "0101", "0104", "0105", "0106", "0107", "0108", "0109",
                    "010A", "010B", "010C", "010D", "010E", "010F", "0110",
                    "0111", "0112", "0113", "0114", "0115", "011C", "011F",
                    "0121", "012F", "0131", "0142", "0143", "0146", "0149",
                    "014A", "014C", "015C", "015E"}) {
                r.append(cmd).append(" => ").append(sendVehicleRead(cmd)).append("\n");
            }
            r.append("\n--- Freeze-frame verileri (Mode 02) ---\n");
            for (String cmd : new String[]{"020000", "020100", "020500", "020C00", "020D00"}) {
                r.append(cmd).append(" => ").append(sendVehicleRead(cmd)).append("\n");
            }
            r.append("\n--- Okunan arıza kayıtları ---\n");
            r.append("Kayıtlı DTC (Mode 03): ").append(describeResponse("03", sendVehicleRead("03"))).append("\n");
            r.append("Araç içi test sonuçları (Mode 06): ").append(describeResponse("06", sendVehicleRead("06"))).append("\n");
            r.append("Bekleyen DTC (Mode 07): ").append(describeResponse("07", sendVehicleRead("07"))).append("\n");
            r.append("Kalıcı DTC (Mode 0A): ").append(describeResponse("0A", sendVehicleRead("0A"))).append("\n");
            r.append("\n--- Araç kimlik / kalibrasyon bilgileri (Mode 09) ---\n");
            for (String cmd : new String[]{"0902", "0904", "0906"}) {
                r.append(cmd).append(" => ").append(sendVehicleRead(cmd)).append("\n");
            }
            r.append("\n--- Kapsam sınırı ---\n");
            r.append("Standart EOBD genellikle motor/emisyonla ilgili verilere ulaşır. ABS, airbag, BCM, direksiyon, klima, şanzıman ve diğer ECU'lar için üreticiye özgü salt-okunur teşhis erişimi gerekebilir.\n");
            r.append("ECU desteği olmayan PID'ler 'NO DATA' döndürebilir; bu tek başına arıza değildir.\n");
            r.append("Bu rapor yalnızca adaptörün ve aracın cevap verdiği verileri gösterir; hiçbir hata silinmemiştir.\n");
            report = r.toString();
            final String finalText = report;
            runOnUiThread(() -> {
                output.setText(finalText);
                status.setText("OBD okuma tamamlandı. Raporu seçip kopyalayabilir veya paylaşabilirsin.");
                scanButton.setEnabled(true);
                connectButton.setEnabled(true);
                showExportOptions();
            });
        });
    }

    private void showExportOptions() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("OBD raporu hazır")
                .setMessage("Raporu paylaşarak bu sohbete gönderebilirsin. İstersen metin dosyası olarak da kaydedebilirsin.")
                .setPositiveButton("Paylaş", (d, w) -> shareReport())
                .setNeutralButton("Dosyaya kaydet", (d, w) -> saveReport())
                .setNegativeButton("Kapat", null)
                .show();
    }

    private void saveReport() {
        IntentHelper.createTextFile(this, report);
    }

    private void shareReport() {
        android.content.Intent send = new android.content.Intent(android.content.Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(android.content.Intent.EXTRA_SUBJECT, "Captur OBD salt-okunur teşhis raporu");
        send.putExtra(android.content.Intent.EXTRA_TEXT, report);
        startActivity(android.content.Intent.createChooser(send, "OBD raporunu paylaş"));
    }

    private String describeResponse(String command, String raw) {
        if (raw == null) return "Yanıt yok";
        String compact = raw.toUpperCase(Locale.ROOT).replaceAll("[^0-9A-F]", "");
        String cmd = command.toUpperCase(Locale.ROOT);
        if (cmd.equals("03") || cmd.equals("07") || cmd.equals("0A")) {
            String prefix = cmd.equals("03") ? "43" : (cmd.equals("07") ? "47" : "4A");
            int start = compact.indexOf(prefix);
            if (start < 0) return raw;
            String payload = compact.substring(start + 2);
            List<String> dtcs = new ArrayList<>();
            for (int i = 0; i + 3 < payload.length(); i += 4) {
                String code = decodeDtc(payload.substring(i, i + 4));
                if (code != null) dtcs.add(code);
            }
            return raw + (dtcs.isEmpty() ? " | Kod bildirilmedi" : " | Kodlar: " + dtcs);
        }
        if (cmd.length() == 4 && cmd.startsWith("01")) {
            String pid = cmd.substring(2);
            String prefix = "41" + pid;
            int start = compact.indexOf(prefix);
            if (start < 0 || compact.length() < start + 6) return raw;
            int a = Integer.parseInt(compact.substring(start + 4, start + 6), 16);
            int b = compact.length() >= start + 8
                    ? Integer.parseInt(compact.substring(start + 6, start + 8), 16) : 0;
            double value;
            switch (pid) {
                case "04": value = a * 100.0 / 255.0; return raw + String.format(Locale.US, " | Motor yükü: %.1f%%", value);
                case "05": return raw + " | Soğutma suyu: " + (a - 40) + " °C";
                case "0C": value = ((a * 256.0) + b) / 4.0; return raw + String.format(Locale.US, " | Motor devri: %.0f rpm", value);
                case "0D": return raw + " | Araç hızı: " + a + " km/s";
                case "0F": return raw + " | Emme havası: " + (a - 40) + " °C";
                case "10": value = ((a * 256.0) + b) / 100.0; return raw + String.format(Locale.US, " | Hava akışı: %.2f g/s", value);
                case "11": value = a * 100.0 / 255.0; return raw + String.format(Locale.US, " | Gaz kelebeği: %.1f%%", value);
                case "2F": value = a * 100.0 / 255.0; return raw + String.format(Locale.US, " | Yakıt seviyesi: %.1f%%", value);
                case "42": value = ((a * 256.0) + b) / 1000.0; return raw + String.format(Locale.US, " | ECU voltajı: %.2f V", value);
                case "46": return raw + " | Dış hava: " + (a - 40) + " °C";
                case "5C": return raw + " | Motor yağı: " + (a - 40) + " °C";
                case "5E": value = ((a * 256.0) + b) / 20.0; return raw + String.format(Locale.US, " | Yakıt debisi: %.2f L/saat", value);
                default: return raw;
            }
        }
        return raw;
    }

    private String decodeDtc(String bytes) {
        if (bytes == null || bytes.length() != 4 || bytes.equals("0000")) return null;
        int first = Integer.parseInt(bytes.substring(0, 2), 16);
        int second = Integer.parseInt(bytes.substring(2, 4), 16);
        String[] families = {"P", "C", "B", "U"};
        String family = families[(first >> 6) & 0x03];
        int digit2 = (first >> 4) & 0x03;
        int digit3 = first & 0x0F;
        int digit4 = (second >> 4) & 0x0F;
        int digit5 = second & 0x0F;
        return String.format(Locale.US, "%s%d%X%X%X", family, digit2, digit3, digit4, digit5);
    }

    private boolean isAllowedReadRequest(String command) {
        String normalized = command.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
        for (String allowed : READ_ONLY_REQUESTS) if (allowed.equals(normalized)) return true;
        return false;
    }

    private String sendVehicleRead(String command) {
        // Hard whitelist: no Mode 04 (erase), Mode 08 (controls), UDS write/routine/security services.
        if (!isAllowedReadRequest(command)) return "BLOCKED: whitelist dışında komut";
        return sendAdapterCommand(command, 3000);
    }

    private boolean isAllowedTransportCommand(String command) {
        String normalized = command.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
        // Fixed ELM setup commands only; all ECU traffic must match the read-only PID/DTC whitelist.
        String[] adapterSetup = {"ATZ", "ATE0", "ATL0", "ATS0", "ATH0", "ATSP0", "ATDP"};
        for (String allowed : adapterSetup) if (allowed.equals(normalized)) return true;
        return isAllowedReadRequest(normalized);
    }

    private synchronized String sendAdapterCommand(String command, long timeoutMs) {
        if (!isAllowedTransportCommand(command)) return "BLOCKED: transport whitelist dışında komut";
        try {
            if (stream == null || input == null || socket == null || !socket.isConnected()) return "NO CONNECTION";
            stream.write((command + "\r").getBytes(StandardCharsets.US_ASCII));
            stream.flush();
            long end = System.currentTimeMillis() + timeoutMs;
            StringBuilder response = new StringBuilder();
            byte[] buffer = new byte[256];
            while (System.currentTimeMillis() < end && response.length() < 2500) {
                int available = input.available();
                if (available > 0) {
                    int read = input.read(buffer, 0, Math.min(buffer.length, available));
                    if (read > 0) {
                        String chunk = new String(buffer, 0, read, StandardCharsets.US_ASCII);
                        response.append(chunk);
                        if (chunk.contains(">")) break;
                    }
                } else {
                    try { Thread.sleep(40); } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
            String value = response.toString().replace("\r", " ").replace("\n", " ").trim();
            return value.isEmpty() ? "NO RESPONSE / TIMEOUT" : value;
        } catch (Exception e) {
            return "READ ERROR: " + e.getClass().getSimpleName() + " / " + e.getMessage();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == REQUEST_BT_CONNECT && results.length > 0 &&
                results[0] == PackageManager.PERMISSION_GRANTED) {
            status.setText("Bluetooth izni verildi. Eşleştirilmiş OBD adaptörünü seçebilirsin.");
        }
    }

    private void closeConnection() {
        try { if (input != null) input.close(); } catch (Exception ignored) {}
        try { if (stream != null) stream.close(); } catch (Exception ignored) {}
        try { if (socket != null) socket.close(); } catch (Exception ignored) {}
        input = null;
        stream = null;
        socket = null;
    }

    @Override
    protected void onDestroy() {
        closeConnection();
        worker.shutdownNow();
        super.onDestroy();
    }

    private static class IntentHelper {
        static void createTextFile(Activity activity, String text) {
            android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);
            intent.setType("text/plain");
            intent.putExtra(android.content.Intent.EXTRA_TITLE, "Captur_OBD_Teshis.txt");
            activity.startActivityForResult(intent, 8102);
            PendingReports.text = text;
        }
    }

    private static class PendingReports {
        static String text = "";
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 8102 && resultCode == RESULT_OK && data != null && data.getData() != null) {
            try (OutputStream out = getContentResolver().openOutputStream(data.getData())) {
                if (out != null) {
                    out.write(PendingReports.text.getBytes(StandardCharsets.UTF_8));
                    out.flush();
                    Toast.makeText(this, "OBD raporu kaydedildi.", Toast.LENGTH_LONG).show();
                }
            } catch (Exception e) {
                Toast.makeText(this, "Kayıt hatası: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
    }
}
