package com.avernet.portailauto;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Map;

/**
 * Valeurs personnelles nécessaires aux appels Intratone, saisies dans l'app
 * (écran « Réglages ») et stockées uniquement sur le téléphone, dans les
 * préférences privées de l'app. Elles ne sont JAMAIS dans le build : l'APK / le
 * bundle ne contient donc aucune donnée personnelle (voir CLAUDE.md).
 *
 * Les clés reprennent les noms historiques de {@code local.properties}
 * ({@code portail.*}), ce qui permet de coller ces lignes telles quelles dans
 * l'écran de réglages.
 */
public final class AppConfig {

    /** Champ {@code app_token} de /api/auth/device (secret applicatif Intratone). */
    public static final String APP_TOKEN = "portail.appToken";
    /** Champ {@code tel} de /api/auth/device : numéro PERSONNEL de l'utilisateur. */
    public static final String TEL = "portail.tel";
    /** Champ {@code device_id} de /api/auth/device. */
    public static final String DEVICE_ID = "portail.deviceId";
    /** Champ {@code phonenumber} de l'ouverture : numéro DU PORTAIL (≠ {@link #TEL}). */
    public static final String GATE_PHONE = "portail.gatePhone";
    /** Champ {@code access_id} de l'ouverture. */
    public static final String ACCESS_ID = "portail.accessId";

    public static final String[] KEYS = {APP_TOKEN, TEL, DEVICE_ID, GATE_PHONE, ACCESS_ID};

    private static final String PREFS_NAME = "portail_config";

    private AppConfig() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    /** Valeur enregistrée (sans espaces autour), ou chaîne vide si absente. */
    public static String get(Context context, String key) {
        return prefs(context).getString(key, "").trim();
    }

    public static void save(Context context, Map<String, String> values) {
        SharedPreferences.Editor editor = prefs(context).edit();
        for (String key : KEYS) {
            String value = values.get(key);
            editor.putString(key, value == null ? "" : value.trim());
        }
        editor.apply();
    }

    /** Vrai si les 5 valeurs sont renseignées. */
    public static boolean isComplete(Context context) {
        for (String key : KEYS) {
            if (get(context, key).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Empreinte des valeurs actuelles, pour savoir si le client doit être reconstruit. */
    static String fingerprint(Context context) {
        StringBuilder builder = new StringBuilder();
        for (String key : KEYS) {
            builder.append(get(context, key)).append('\u0000');
        }
        return builder.toString();
    }
}
