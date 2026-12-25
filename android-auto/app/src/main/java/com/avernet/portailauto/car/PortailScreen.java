package com.avernet.portailauto.car;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.car.app.CarContext;
import androidx.car.app.CarToast;
import androidx.car.app.Screen;
import androidx.car.app.model.Action;
import androidx.car.app.model.CarColor;
import androidx.car.app.model.CarIcon;
import androidx.car.app.model.GridItem;
import androidx.car.app.model.GridTemplate;
import androidx.car.app.model.ItemList;
import androidx.car.app.model.Template;
import androidx.core.graphics.drawable.IconCompat;

import com.avernet.portailauto.ClientFactory;
import com.avernet.portailauto.IntratoneClient;
import com.avernet.portailauto.R;

/**
 * Écran unique affiché sur le combiné de la voiture : un bouton "Ouvrir le
 * portail". Catégorie IOT de la Car App Library (contrôle d'un équipement
 * connecté), limitée à GridTemplate/MessageTemplate côté host.
 */
public final class PortailScreen extends Screen {

    private static final String TAG = "PortailAuto";

    private boolean loading = false;

    public PortailScreen(@NonNull CarContext carContext) {
        super(carContext);
    }

    @NonNull
    @Override
    public Template onGetTemplate() {
        Log.i(TAG, "Screen.onGetTemplate (loading=" + loading + ")");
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
        CarIcon icon = new CarIcon.Builder(
                IconCompat.createWithResource(getCarContext(), R.drawable.ic_gate))
                .setTint(CarColor.DEFAULT)
                .build();

        GridItem.Builder itemBuilder = new GridItem.Builder();
        if (loading) {
            // Un GridItem en chargement ne doit pas porter d'image.
            itemBuilder.setTitle(getCarContext().getString(R.string.open_button_loading))
                    .setLoading(true);
        } else {
            itemBuilder.setTitle(getCarContext().getString(R.string.open_button_idle))
                    .setImage(icon)
                    .setOnClickListener(this::onOpenClicked);
        }

        ItemList itemList = new ItemList.Builder()
                .addItem(itemBuilder.build())
                .build();

        return new GridTemplate.Builder()
                .setTitle(getCarContext().getString(R.string.app_name))
                .setHeaderAction(Action.APP_ICON)
                .setSingleList(itemList)
                .build();
    }

    private void onOpenClicked() {
        if (loading) {
            return;
        }
        loading = true;
        invalidate();

        IntratoneClient client = ClientFactory.get();
        client.openGate(new IntratoneClient.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                loading = false;
                String message = getCarContext().getString(R.string.status_success);
                CarToast.makeText(getCarContext(), message, CarToast.LENGTH_LONG).show();
                invalidate();
            }

            @Override
            public void onError(Exception error) {
                loading = false;
                String message = getCarContext().getString(
                        R.string.status_error, String.valueOf(error.getMessage()));
                CarToast.makeText(getCarContext(), message, CarToast.LENGTH_LONG).show();
                invalidate();
            }
        });
    }
}
