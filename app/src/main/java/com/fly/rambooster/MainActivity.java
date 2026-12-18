package com.fly.rambooster;

import android.app.Activity;
import android.app.AlertDialog;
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
    private Button check, create;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(16,16,16,16);
        TextView title = new TextView(this);
        title.setText("Fly RAM Booster 1.2\nДиагностика и управление SWAP\nСоздание SWAP возможно только при поддержке ядра и наличии системных команд.");
        title.setTextSize(18);
        root.addView(title);
        check = new Button(this);
        check.setText("Проверить телефон");
        root.addView(check);
        create = new Button(this);
        create.setText("Создать и включить SWAP 128 МБ");
        root.addView(create);
        ScrollView scroll = new ScrollView(this);
        output = new TextView(this);
        output.setTextSize(14);
        scroll.addView(output);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        check.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { runCheck(); }
        });
        create.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { confirmCreate(); }
        });
    }

    private String readFile(String path) {
        StringBuilder b = new StringBuilder();
        BufferedReader r = null;
        try {
            r = new BufferedReader(new FileReader(path));
            String line;
            while ((line = r.readLine()) != null) b.append(line).append('\n');
        } catch (Exception e) { return "Не удалось прочитать: " + e.getMessage() + "\n"; }
        finally { try { if (r != null) r.close(); } catch (Exception ignored) {} }
        return b.toString();
    }

    private String runRoot(String command) {
        StringBuilder b = new StringBuilder();
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", command});
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line;
            while ((line = r.readLine()) != null) b.append(line).append('\n');
            BufferedReader er = new BufferedReader(new InputStreamReader(p.getErrorStream()));
            while ((line = er.readLine()) != null) b.append(line).append('\n');
            int code = p.waitFor();
            b.append("Код: ").append(code).append('\n');
        } catch (Exception e) { b.append("Ошибка su: ").append(e.toString()).append('\n'); }
        return b.toString();
    }

    private String memoryInfo() {
        String raw = readFile("/proc/meminfo");
        if (raw.startsWith("Не удалось")) return raw;
        StringBuilder b = new StringBuilder();
        String[] keys = {"MemTotal:", "MemFree:", "MemAvailable:", "SwapTotal:", "SwapFree:", "Cached:", "Buffers:"};
        for (String key : keys) {
            boolean found = false;
            for (String line : raw.split("\\n")) if (line.startsWith(key)) {
                b.append(line).append('\n'); found = true; break;
            }
            if (!found) b.append(key).append(" отсутствует\n");
        }
        return b.toString();
    }

    private String findCommand(String name) {
        String[] dirs = {"/system/bin/", "/system/xbin/", "/sbin/", "/vendor/bin/"};
        for (String dir : dirs) {
            File f = new File(dir + name);
            if (f.exists() && f.canExecute()) return f.getAbsolutePath();
        }
        return null;
    }

    private String rootCheck() {
        return runRoot("id");
    }

    private String sdInfo() {
        File dir = Environment.getExternalStorageDirectory();
        StringBuilder b = new StringBuilder();
        b.append("Путь: ").append(dir.getAbsolutePath()).append('\n');
        b.append("Состояние: ").append(Environment.getExternalStorageState()).append('\n');
        try {
            StatFs s = new StatFs(dir.getAbsolutePath());
            long total = (long)s.getBlockCount() * s.getBlockSize();
            long free = (long)s.getAvailableBlocks() * s.getBlockSize();
            b.append(String.format(Locale.US, "Всего: %.2f ГБ; свободно: %.2f ГБ\n",
                total / 1073741824.0, free / 1073741824.0));
            b.append("Запись приложением: ").append(dir.canWrite() ? "да" : "нет").append('\n');
        } catch (Exception e) { b.append("StatFs: ").append(e.toString()).append('\n'); }
        return b.toString();
    }

    private String commandInfo() {
        StringBuilder b = new StringBuilder();
        String[] names = {"mkswap", "swapon", "swapoff", "dd"};
        for (String n : names) {
            String p = findCommand(n);
            b.append(n).append(": ").append(p == null ? "не найдено" : p).append('\n');
        }
        return b.toString();
    }

    private void runCheck() {
        check.setEnabled(false);
        output.setText("Проверка...\n");
        new Thread(new Runnable() {
            @Override public void run() {
                final String report = "ROOT (uid=0 должен присутствовать):\n" + rootCheck() +
                    "\nТЕКУЩИЙ SWAP:\n" + readFile("/proc/swaps") +
                    "\nПАМЯТЬ:\n" + memoryInfo() +
                    "\nСИСТЕМНЫЕ КОМАНДЫ:\n" + commandInfo() +
                    "\nНАКОПИТЕЛЬ:\n" + sdInfo() +
                    "\nПАРАМЕТРЫ ЯДРА:\n/proc/config.gz: " + (new File("/proc/config.gz").exists() ? "есть" : "нет") +
                    "\n/proc/sys/vm/swappiness: " + (new File("/proc/sys/vm/swappiness").exists() ? "есть" : "нет") +
                    "\n\nПримечание: наличие swappiness не доказывает поддержку SWAP.\n";
                runOnUiThread(new Runnable() {
                    @Override public void run() { output.setText(report); check.setEnabled(true); }
                });
            }
        }).start();
    }

    private void confirmCreate() {
        new AlertDialog.Builder(this)
            .setTitle("Создать SWAP 128 МБ?")
            .setMessage("Программа проверит Root и наличие mkswap/swapon. Если инструменты отсутствуют, файл не будет создан. Если команда включения завершится ошибкой, программа удалит созданный файл. SWAP на карте памяти может работать медленно и увеличивать её износ.")
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Продолжить", new android.content.DialogInterface.OnClickListener() {\n                @Override public void onClick(android.content.DialogInterface dialog, int which) { createSwap(); }\n            })
            .show();
    }

    private void createSwap() {
        if (!Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState())) {
            output.setText("ОШИБКА: внешний накопитель не подключён.");
            return;
        }
        final File dir = Environment.getExternalStorageDirectory();
        final File swap = new File(dir, "flyram.swap");
        if (swap.exists()) {
            output.setText("Файл " + swap.getAbsolutePath() + " уже существует. Ничего не изменено. Сначала проверь его вручную.");
            return;
        }
        final String mkswap = findCommand("mkswap");
        final String swapon = findCommand("swapon");
        final String dd = findCommand("dd");
        if (mkswap == null || swapon == null || dd == null) {
            output.setText("Создание отменено: не найдены необходимые команды.\nmkswap: " + mkswap + "\nswapon: " + swapon + "\ndd: " + dd + "\nФайл не создавался.");
            return;
        }
        create.setEnabled(false);
        check.setEnabled(false);
        output.setText("Проверка Root и создание SWAP...");
        new Thread(new Runnable() {
            @Override public void run() {
                String path = swap.getAbsolutePath();
                String quoted = "'" + path.replace("'", "'\\''") + "'";
                String script = "id; " +
                    "test \"$(id -u)\" = 0 || exit 20; " +
                    "test -x '" + mkswap + "' && test -x '" + swapon + "' && test -x '" + dd + "' || exit 21; " +
                    "'" + dd + "' if=/dev/zero of=" + quoted + " bs=1M count=128 || { rm -f " + quoted + "; exit 22; }; " +
                    "'" + mkswap + "' " + quoted + " || { rm -f " + quoted + "; exit 23; }; " +
                    "'" + swapon + "' " + quoted + " || { rm -f " + quoted + "; exit 24; }; " +
                    "cat /proc/swaps";
                final String result = runRoot(script);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        output.setText("РЕЗУЛЬТАТ СОЗДАНИЯ SWAP:\n" + result +
                            "\nПроверь, появилась ли строка flyram.swap в /proc/swaps. Если команда завершилась ошибкой, пришли этот результат.");
                        create.setEnabled(true);
                        check.setEnabled(true);
                    }
                });
            }
        }).start();
    }
}