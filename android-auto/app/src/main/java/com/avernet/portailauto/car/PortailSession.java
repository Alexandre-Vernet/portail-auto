package com.avernet.portailauto.car;

import android.content.Intent;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.car.app.Screen;
import androidx.car.app.Session;

public final class PortailSession extends Session {

    private static final String TAG = "PortailAuto";

    @NonNull
    @Override
    public Screen onCreateScreen(@NonNull Intent intent) {
        Log.i(TAG, "Session.onCreateScreen, carApiLevel=" + getCarContext().getCarAppApiLevel());
        return new PortailScreen(getCarContext());
    }
}
