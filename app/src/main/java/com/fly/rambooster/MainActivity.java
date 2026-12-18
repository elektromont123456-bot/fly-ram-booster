package com.fly.rambooster;

import android.app.Activity;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.InputStreamReader;
import java.util.Locale;

public class MainActivity extends Activity {
    private TextView output;
    private Button check;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(16,16,16,16);
        TextView title = new TextView(this);
        title.setText("Fly RAM Booster\nРасширенная диагностика Root и SWAP\n\nПрограмма пока ничего не создаёт и не включает.");
        title.setTextSize(18);
        root.addView(title);
        check = new Button(this);
        check.setText("Проверить телефон");
        root.addView(check);
        ScrollView scroll = new ScrollView(this);
        output = new TextView(this);
        output.setTextSize(14);
        scroll.addView(output);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        check.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { runCheck(); }
        });
    }

    private String readFile(String path) {
        StringBuilder b = new StringBuilder();
        BufferedReader r = null;
        try {
            r = new BufferedReader(new FileReader(path));
            String line;
            while ((line = r.readLine()) != null) b.append(line).append('\n');
        } catch (Exception e) {
            return "Не удалось прочитать: " + e.getMessage() + "\n";
        } finally {
            try { if (r != null) r.close(); } catch (Exception ignored) {}
        }
        return b.toString();
    }

    private String memoryInfo() {
        String raw = readFile("/proc/meminfo");
        if (raw.startsWith("Не удалось")) return raw;
        StringBuilder b = new StringBuilder();
        String[] wanted = {"MemTotal:", "MemFree:", "MemAvailable:", "SwapTotal:", "SwapFree:", "Cached:", "Buffers:"};
        String[] lines = raw.split("\\n");
        for (String key : wanted) {
            boolean found = false;
            for (String line : lines) {
                if (line.startsWith(key)) {
                    b.append(line).append('\n');
                    found = true;
                    break;
                }
            }
            if (!found && !key.equals("MemAvailable:")) b.append(key).append(" отсутствует в этом ядре\n");
        }
        return b.toString();
    }

    private String commandCheck() {
        String[] names = {"mkswap", "swapon", "swapoff"};
        String[] dirs = {"/system/bin/", "/system/xbin/", "/sbin/", "/vendor/bin/"};
        StringBuilder b = new StringBuilder();
        for (String name : names) {
            boolean found = false;
            for (String dir : dirs) {
                File f = new File(dir + name);
                if (f.exists() && f.canExecute()) {
                    b.append(name).append(": найдено ").append(f.getAbsolutePath()).append('\n');
                    found = true;
                    break;
                }
            }
            if (!found) b.append(name).append(": не найдено в стандартных каталогах\n");
        }
        return b.toString();
    }

    private String rootCheck() {
        StringBuilder b = new StringBuilder();
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", "id"});
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line;
            while ((line = r.readLine()) != null) b.append(line).append('\n');
            BufferedReader er = new BufferedReader(new InputStreamReader(p.getErrorStream()));
            while ((line = er.readLine()) != null) b.append(line).append('\n');
            int code = p.waitFor();
            if (code == 0 && b.toString().contains("uid=0")) b.append("ИТОГ: Root подтверждён\n");
            else b.append("ИТОГ: Root не подтверждён (код ").append(code).append(")\n");
        } catch (Exception e) {
            b.append("Проверка su не удалась: ").append(e.toString()).append('\n');
        }
        return b.toString();
    }

    private String sdInfo() {
        StringBuilder b = new StringBuilder();
        File dir = Environment.getExternalStorageDirectory();
        b.append("Путь: ").append(dir.getAbsolutePath()).append('\n');
        b.append("Состояние: ").append(Environment.getExternalStorageState()).append('\n');
        if (Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState())) {
            try {
                StatFs s = new StatFs(dir.getAbsolutePath());
                long block = s.getBlockSize();
                long total = ((long)s.getBlockCount()) * block;
                long free = ((long)s.getAvailableBlocks()) * block;
                b.append(String.format(Locale.US, "Всего: %.2f ГБ\nСвободно: %.2f ГБ\n",
                    total / 1073741824.0, free / 1073741824.0));
                File test = new File(dir, ".fly_ram_test");
                b.append("Проверка каталога: ").append(dir.exists() && dir.canRead() ? "доступен для чтения" : "нет доступа на чтение").append('\n');
                b.append("Запись: ").append(dir.canWrite() ? "разрешена" : "не разрешена").append('\n');
            } catch (Exception e) {
                b.append("Ошибка StatFs: ").append(e.toString()).append('\n');
            }
        } else {
            b.append("Накопитель не подключён для чтения/записи.\n");
        }
        return b.toString();
    }

    private String kernelInfo() {
        StringBuilder b = new StringBuilder();
        File config = new File("/proc/config.gz");
        b.append("/proc/config.gz: ").append(config.exists() ? "есть файл конфигурации ядра" : "не найден").append('\n');
        File swappiness = new File("/proc/sys/vm/swappiness");
        b.append("/proc/sys/vm/swappiness: ").append(swappiness.exists() ? "параметр найден" : "не найден").append('\n');
        b.append("Важно: наличие этих файлов само по себе не подтверждает CONFIG_SWAP.\n");
        return b.toString();
    }

    private void runCheck() {
        check.setEnabled(false);
        output.setText("Проверка телефона...\n");
        new Thread(new Runnable() {
            @Override public void run() {
                final StringBuilder report = new StringBuilder();
                report.append("ROOT (su):\n").append(rootCheck()).append('\n');
                report.append("ТЕКУЩАЯ ПОДКАЧКА (/proc/swaps):\n").append(readFile("/proc/swaps")).append('\n');
                report.append("ПАМЯТЬ (/proc/meminfo, чтение напрямую):\n").append(memoryInfo()).append('\n');
                report.append("КОМАНДЫ SWAP:\n").append(commandCheck()).append('\n');
                report.append("SD-КАРТА / ВНЕШНИЙ НАКОПИТЕЛЬ:\n").append(sdInfo()).append('\n');
                report.append("ДОПОЛНИТЕЛЬНАЯ ПРОВЕРКА ЯДРА:\n").append(kernelInfo()).append('\n');
                report.append("ВАЖНО: это только диагностика. Файл SWAP не создан и не включён.\n");
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        output.setText(report.toString());
                        check.setEnabled(true);
                    }
                });
            }
        }).start();
    }
}