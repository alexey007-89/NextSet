package app.nextset.gym;

import android.app.Activity;
import android.os.Bundle;
import android.widget.ScrollView;
import android.widget.TextView;

public final class HealthPermissionsActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("Next Set · Health Connect");
        ScrollView scroll = new ScrollView(this);
        TextView explanation = new TextView(this);
        int padding = Math.round(24 * getResources().getDisplayMetrics().density);
        explanation.setPadding(padding, padding, padding, padding);
        explanation.setTextSize(17);
        explanation.setText("Next Set запрашивает разрешение записывать тренировки в Health Connect.\n\n"
                + "Когда ты выбираешь выгрузку, приложение передаёт название, тип и время выбранной "
                + "тренировки. Вес, повторы и подходы хранятся на устройстве в истории Next Set.\n\n"
                + "Доступ можно отозвать, а выгруженные тренировки удалить в настройках Health Connect.");
        scroll.addView(explanation);
        setContentView(scroll);
    }
}

