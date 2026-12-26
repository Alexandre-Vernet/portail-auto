package com.avernet.portailauto;

import android.content.Context;

/**
 * Point d'accès unique à l'{@link IntratoneClient}, partagé entre l'activité
 * téléphone et le service Android Auto pour réutiliser le même JWT en cache.
 * Les valeurs viennent de {@link AppConfig} ; si elles changent (écran de
 * réglages), le client est reconstruit et le JWT en cache abandonné.
 */
public final class ClientFactory {

    private static IntratoneClient instance;
    private static String instanceFingerprint;

    private ClientFactory() {
    }

    public static synchronized IntratoneClient get(Context context) {
        Context app = context.getApplicationContext();
        String fingerprint = AppConfig.fingerprint(app);
        if (instance == null || !fingerprint.equals(instanceFingerprint)) {
            instance = new IntratoneClient(
                    AppConfig.get(app, AppConfig.APP_TOKEN),
                    AppConfig.get(app, AppConfig.TEL),
                    AppConfig.get(app, AppConfig.DEVICE_ID),
                    AppConfig.get(app, AppConfig.GATE_PHONE),
                    AppConfig.get(app, AppConfig.ACCESS_ID),
                    BuildConfig.PORTAIL_APP_VERSION);
            instanceFingerprint = fingerprint;
        }
        return instance;
    }
}
