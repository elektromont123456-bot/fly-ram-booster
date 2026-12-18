package com.fly.rambooster;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.InputStreamReader;

public class MainActivity extends Activity {
    private TextView output;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(16,16,16,16);
        TextView title = new TextView(this);
        title.setText("Fly RAM Booster\nДиагностика Root и SWAP\n\nПока ничего не включает и не изменяет.");
        title.setTextSize(18);
        root.addView(title);
        Button check = new Button(this);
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
    private String run(String command) {
        StringBuilder b = new StringBuilder();
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"/system/bin/sh", "-c", command + " 2>&1"});
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line;
            while ((line = r.readLine()) != null) b.append(line).append('\n');
            int code = p.waitFor();
            if (b.length() == 0) b.append("(пустой вывод)");
            b.append("[код завершения: ").append(code).append("]\n");
        } catch (Exception e) { b.append("Ошибка: ").append(e.toString()).append('\n'); }
        return b.toString();
    }
    private void runCheck() {
        output.setText("Проверка...\n\n");
        final StringBuilder report = new StringBuilder();
        report.append("ROOT (проверка su):\n").append(run("su -c id")).append('\n');
        report.append("ПОДКАЧКА СЕЙЧАС (/proc/swaps):\n").append(run("cat /proc/swaps")).append('\n');
        report.append("ПАМЯТЬ (/proc/meminfo):\n").append(run("grep -E 'MemTotal|MemFree|MemAvailable|SwapTotal|SwapFree' /proc/meminfo")).append('\n');
        report.append("ПОДДЕРЖКА КОМАНД:\n").append(run("for x in mkswap swapon swapoff; do command -v $x || echo $x: не найдено; done")).append('\n');
        report.append("SD-КАРТА (/sdcard):\n").append(run("df -k /sdcard")).append('\n');
        report.append("ВАЖНО: это только диагностика. Файл SWAP не создан и не включён.\n");
        output.setText(report.toString());
    }
}
