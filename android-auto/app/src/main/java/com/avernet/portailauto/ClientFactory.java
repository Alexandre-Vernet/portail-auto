package com.avernet.portailauto;

/**
 * Point d'accès unique à l'{@link IntratoneClient}, partagé entre l'activité
 * téléphone et le service Android Auto pour réutiliser le même JWT en cache.
 */
public final class ClientFactory {

    private static volatile IntratoneClient instance;

    private ClientFactory() {
    }

    public static IntratoneClient get() {
        IntratoneClient result = instance;
        if (result == null) {
            synchronized (ClientFactory.class) {
                result = instance;
                if (result == null) {
                    result = new IntratoneClient(
                            BuildConfig.PORTAIL_APP_TOKEN,
                            BuildConfig.PORTAIL_TEL,
                            BuildConfig.PORTAIL_DEVICE_ID,
                            BuildConfig.PORTAIL_GATE_PHONE,
                            BuildConfig.PORTAIL_ACCESS_ID,
                            BuildConfig.PORTAIL_APP_VERSION);
                    instance = result;
                }
            }
        }
        return result;
    }
}
