package com.avernet.portailauto.car;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.car.app.CarContext;
import androidx.car.app.CarToast;
import androidx.car.app.Screen;
import androidx.car.app.model.Action;
import androidx.car.app.model.CarColor;
import androidx.car.app.model.CarIcon;
import androidx.car.app.model.MessageTemplate;
import androidx.car.app.model.Template;
import androidx.core.graphics.drawable.IconCompat;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import com.avernet.portailauto.ClientFactory;
import com.avernet.portailauto.GateState;
import com.avernet.portailauto.IntratoneClient;
import com.avernet.portailauto.R;

import java.text.DateFormat;
import java.util.Date;

/**
 * Écran unique affiché sur l'écran de la voiture : un message centré avec une
 * icône d'état et un bouton « Ouvrir le portail ». Le bouton et l'icône passent
 * au vert (coche) après l'ouverture, au rouge (!) en cas d'échec, puis
 * reviennent à l'état normal.
 *
 * Gabarit MessageTemplate (choisi après comparaison avec GridTemplate et
 * PaneTemplate, voir docs/02-android-auto.md). C'est l'hôte Android Auto qui
 * dessine l'écran, on ne contrôle que les éléments du template.
 */
public final class PortailScreen extends Screen {

    private static final String TAG = "PortailAuto";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable backToIdle = () -> {
        state = GateState.IDLE;
        statusLine = null;
        invalidate();
    };

    private GateState state = GateState.IDLE;
    /** Texte de la ligne d'état ; null = texte par défaut de l'état courant. */
    private String statusLine = null;

    public PortailScreen(@NonNull CarContext carContext) {
        super(carContext);
        getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override
            public void onDestroy(@NonNull LifecycleOwner owner) {
                handler.removeCallbacks(backToIdle);
            }
        });
    }

    @NonNull
    @Override
    public Template onGetTemplate() {
        Log.i(TAG, "Screen.onGetTemplate (state=" + state + ")");
        try {
            Template template = buildTemplate();
            Log.i(TAG, "Screen.onGetTemplate: template construit");
            return template;
        } catch (RuntimeException | Error e) {
            // L'hôte Android Auto n'affiche qu'un écran d'erreur générique :
            // on journalise la vraie cause (adb logcat -s PortailAuto).
            Log.e(TAG, "onGetTemplate a échoué", e);
            throw e;
        }
    }

    private Template buildTemplate() {
        MessageTemplate.Builder message = new MessageTemplate.Builder(currentStatusLine())
                .setTitle(getCarContext().getString(R.string.app_name))
                .setHeaderAction(Action.APP_ICON);
        if (state == GateState.LOADING) {
            // Un message en chargement ne doit porter ni icône ni action.
            message.setLoading(true);
        } else {
            CarIcon icon = new CarIcon.Builder(
                    IconCompat.createWithResource(getCarContext(), state.iconRes))
                    .build();
            Action open = new Action.Builder()
                    .setTitle(getCarContext().getString(R.string.open_button_idle))
                    .setBackgroundColor(buttonColor())
                    .setFlags(Action.FLAG_PRIMARY)
                    .setOnClickListener(this::onOpenClicked)
                    .build();
            message.setIcon(icon).addAction(open);
        }
        return message.build();
    }

    private CarColor buttonColor() {
        switch (state) {
            case SUCCESS:
                return CarColor.GREEN;
            case ERROR:
                return CarColor.RED;
            default:
                return CarColor.BLUE;
        }
    }

    private String currentStatusLine() {
        if (statusLine != null) {
            return statusLine;
        }
        return getCarContext().getString(state == GateState.LOADING
                ? R.string.status_loading
                : R.string.status_idle);
    }

    private void onOpenClicked() {
        if (state == GateState.LOADING) {
            return;
        }
        handler.removeCallbacks(backToIdle);
        state = GateState.LOADING;
        statusLine = null;
        invalidate();

        IntratoneClient client = ClientFactory.get(getCarContext());
        client.openGate(new IntratoneClient.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                state = GateState.SUCCESS;
                String time = DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date());
                statusLine = getCarContext().getString(R.string.status_success, time);
                scheduleReturnToIdle();
                invalidate();
            }

            @Override
            public void onError(Exception error) {
                Log.e(TAG, "Ouverture échouée", error);
                state = GateState.ERROR;
                statusLine = getCarContext().getString(R.string.status_error);
                String detail = getCarContext().getString(
                        R.string.error_detail, String.valueOf(error.getMessage()));
                CarToast.makeText(getCarContext(), detail, CarToast.LENGTH_LONG).show();
                scheduleReturnToIdle();
                invalidate();
            }
        });
    }

    private void scheduleReturnToIdle() {
        handler.removeCallbacks(backToIdle);
        handler.postDelayed(backToIdle, GateState.RESULT_DISPLAY_MILLIS);
    }
}
