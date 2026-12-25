package com.avernet.portailauto.car;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.car.app.CarAppService;
import androidx.car.app.Session;
import androidx.car.app.validation.HostValidator;

/**
 * Point d'entrée Android Auto. L'app n'est jamais publiée sur le Play Store
 * (sideload personnel uniquement), donc on autorise tous les hôtes plutôt que
 * de maintenir une liste d'empreintes de certificats.
 */
public final class PortailCarAppService extends CarAppService {

    private static final String TAG = "PortailAuto";

    @Override
    public void onCreate() {
        super.onCreate();
        Log.i(TAG, "CarAppService.onCreate");
    }

    @NonNull
    @Override
    public HostValidator createHostValidator() {
        Log.i(TAG, "CarAppService.createHostValidator");
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR;
    }

    @NonNull
    @Override
    public Session onCreateSession() {
        Log.i(TAG, "CarAppService.onCreateSession");
        return new PortailSession();
    }
}
