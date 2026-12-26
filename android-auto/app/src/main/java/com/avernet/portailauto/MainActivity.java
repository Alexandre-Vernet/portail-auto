package com.avernet.portailauto;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.text.DateFormat;
import java.util.Date;

/**
 * Écran téléphone : un grand bouton rond « Ouvrir le portail » et une ligne
 * d'état, avec la même présentation (couleurs, icônes, états) que l'écran
 * voiture (voir car/PortailScreen). Sert aussi à tester sans la voiture.
 */
public final class MainActivity extends AppCompatActivity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable backToIdle = () -> render(GateState.IDLE, null);

    private View openButton;
    private ImageView stateIcon;
    private ProgressBar progress;
    private TextView statusText;
    /** Couleur de texte d'origine (thème clair/sombre), restaurée à l'état IDLE. */
    private ColorStateList defaultStatusColors;

    private GateState state = GateState.IDLE;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        openButton = findViewById(R.id.open_button);
        stateIcon = findViewById(R.id.state_icon);
        progress = findViewById(R.id.progress);
        statusText = findViewById(R.id.status_text);
        defaultStatusColors = statusText.getTextColors();

        openButton.setOnClickListener(v -> onOpenClicked());
        findViewById(R.id.settings_button).setOnClickListener(v -> openSettings());
        render(GateState.IDLE, null);

        // Premier lancement : les valeurs personnelles ne sont pas dans le build,
        // il faut les saisir une fois.
        if (!AppConfig.isComplete(this)) {
            openSettings();
        }
    }

    private void openSettings() {
        startActivity(new Intent(this, SettingsActivity.class));
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(backToIdle);
        super.onDestroy();
    }

    private void onOpenClicked() {
        if (state == GateState.LOADING) {
            return;
        }
        if (!AppConfig.isComplete(this)) {
            openSettings();
            return;
        }
        handler.removeCallbacks(backToIdle);
        render(GateState.LOADING, null);

        ClientFactory.get(this).openGate(new IntratoneClient.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                String time = DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date());
                render(GateState.SUCCESS, getString(R.string.status_success, time));
                handler.postDelayed(backToIdle, GateState.RESULT_DISPLAY_MILLIS);
            }

            @Override
            public void onError(Exception error) {
                // Sur le téléphone, on affiche le détail de l'erreur (utile
                // pour diagnostiquer) plutôt que le message générique.
                String detail = getString(R.string.error_detail, String.valueOf(error.getMessage()));
                render(GateState.ERROR, detail);
                handler.postDelayed(backToIdle, GateState.RESULT_DISPLAY_MILLIS);
            }
        });
    }

    /** Met à jour icône, indicateur de chargement et ligne d'état. */
    private void render(GateState newState, String statusOverride) {
        state = newState;
        stateIcon.setImageResource(newState.iconRes);
        progress.setVisibility(newState == GateState.LOADING ? View.VISIBLE : View.GONE);
        openButton.setEnabled(newState != GateState.LOADING);

        int textRes;
        int colorRes;
        switch (newState) {
            case LOADING:
                textRes = R.string.status_loading;
                colorRes = R.color.portail_primary;
                break;
            case SUCCESS:
                textRes = R.string.status_success;
                colorRes = R.color.portail_success;
                break;
            case ERROR:
                textRes = R.string.status_error;
                colorRes = R.color.portail_error;
                break;
            case IDLE:
            default:
                textRes = R.string.status_idle;
                colorRes = 0;
                break;
        }

        statusText.setText(statusOverride != null ? statusOverride : getString(textRes));
        if (colorRes != 0) {
            statusText.setTextColor(ContextCompat.getColor(this, colorRes));
        } else {
            statusText.setTextColor(defaultStatusColors);
        }
    }
}
