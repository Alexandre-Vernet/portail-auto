package com.avernet.portailauto;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Saisie des 5 valeurs personnelles (voir {@link AppConfig}). Permet aussi de
 * coller d'un coup des lignes {@code portail.xxx=valeur} depuis le
 * presse-papiers, pour ne pas retaper des valeurs longues sur le téléphone.
 */
public final class SettingsActivity extends AppCompatActivity {

    private final Map<String, EditText> fields = new LinkedHashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        fields.put(AppConfig.APP_TOKEN, (EditText) findViewById(R.id.field_app_token));
        fields.put(AppConfig.TEL, (EditText) findViewById(R.id.field_tel));
        fields.put(AppConfig.DEVICE_ID, (EditText) findViewById(R.id.field_device_id));
        fields.put(AppConfig.GATE_PHONE, (EditText) findViewById(R.id.field_gate_phone));
        fields.put(AppConfig.ACCESS_ID, (EditText) findViewById(R.id.field_access_id));

        for (Map.Entry<String, EditText> entry : fields.entrySet()) {
            entry.getValue().setText(AppConfig.get(this, entry.getKey()));
        }

        findViewById(R.id.import_button).setOnClickListener(v -> importFromClipboard());
        findViewById(R.id.save_button).setOnClickListener(v -> save());
    }

    private void importFromClipboard() {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = clipboard == null ? null : clipboard.getPrimaryClip();
        CharSequence text = (clip == null || clip.getItemCount() == 0)
                ? null : clip.getItemAt(0).coerceToText(this);
        if (text == null) {
            Toast.makeText(this, R.string.settings_import_empty, Toast.LENGTH_LONG).show();
            return;
        }

        int imported = 0;
        for (String line : text.toString().split("\\r?\\n")) {
            int eq = line.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            EditText field = fields.get(line.substring(0, eq).trim());
            if (field != null) {
                field.setText(line.substring(eq + 1).trim());
                imported++;
            }
        }
        Toast.makeText(this,
                imported > 0 ? getString(R.string.settings_import_done, imported)
                        : getString(R.string.settings_import_empty),
                Toast.LENGTH_LONG).show();
    }

    private void save() {
        Map<String, String> values = new LinkedHashMap<>();
        for (Map.Entry<String, EditText> entry : fields.entrySet()) {
            values.put(entry.getKey(), entry.getValue().getText().toString());
        }
        AppConfig.save(this, values);

        if (AppConfig.isComplete(this)) {
            Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show();
            finish();
        } else {
            Toast.makeText(this, R.string.settings_incomplete, Toast.LENGTH_LONG).show();
        }
    }
}
