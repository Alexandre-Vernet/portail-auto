package com.avernet.portailauto;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Reproduit les deux appels HTTP de l'app "My Intratone" identifiés par
 * reverse engineering (voir docs/01-capture.md) :
 *
 *   1. POST /api/auth/device   -> obtient un JWT
 *   2. POST /api/access/open/clemobil (Authorization: Bearer <jwt>) -> ouvre
 *
 * Le JWT est mis en cache en mémoire jusqu'à peu avant son expiration pour
 * éviter de se ré-authentifier à chaque pression du bouton.
 */
public final class IntratoneClient {

    private static final String BASE_URL = "https://sip.intratone.info";
    private static final String APP_ID = "app_apisip_android";

    /** Marge de sécurité avant expiration pour forcer un renouvellement anticipé. */
    private static final long EXPIRY_SAFETY_MARGIN_MILLIS = 60_000L;

    /** Durée de cache par défaut si le serveur ne renvoie pas de date d'expiration exploitable. */
    private static final long DEFAULT_CACHE_DURATION_MILLIS = 5 * 60_000L;

    private static final int TIMEOUT_MILLIS = 15_000;

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(Exception error);
    }

    private final String appToken;
    /** Numéro de téléphone PERSONNEL de l'utilisateur (paramètre "tel" de l'auth). */
    private final String tel;
    private final String deviceId;
    /** Numéro de téléphone DU PORTAIL (paramètre "phonenumber" de l'ouverture), distinct de {@link #tel}. */
    private final String gatePhone;
    private final String accessId;
    private final String appVersion;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private volatile String cachedJwt;
    private volatile long cachedJwtExpiresAtMillis;

    public IntratoneClient(String appToken, String tel, String deviceId, String gatePhone,
                           String accessId, String appVersion) {
        this.appToken = appToken;
        this.tel = tel;
        this.deviceId = deviceId;
        this.gatePhone = gatePhone;
        this.accessId = accessId;
        this.appVersion = appVersion;
    }

    /**
     * Authentifie (si besoin) puis ouvre le portail. Callback appelé sur le
     * thread principal.
     */
    public void openGate(Callback<Void> callback) {
        executor.execute(() -> {
            try {
                if (isBlank(appToken) || isBlank(tel) || isBlank(deviceId)
                        || isBlank(gatePhone) || isBlank(accessId)) {
                    throw new IOException("Réglages incomplets : ouvrez l'app Portail Auto sur le téléphone");
                }
                String jwt = ensureJwt(false);
                try {
                    openAccess(jwt);
                } catch (UnauthorizedException retryTrigger) {
                    // Le JWT en cache a pu expirer entre deux lancements de l'app :
                    // on force un nouveau login puis on retente une seule fois.
                    String freshJwt = ensureJwt(true);
                    openAccess(freshJwt);
                }
                postSuccess(callback, null);
            } catch (Exception e) {
                postError(callback, e);
            }
        });
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private synchronized String ensureJwt(boolean forceRefresh) throws IOException {
        long now = System.currentTimeMillis();
        if (!forceRefresh && cachedJwt != null && now < cachedJwtExpiresAtMillis - EXPIRY_SAFETY_MARGIN_MILLIS) {
            return cachedJwt;
        }
        return authenticate();
    }

    private String authenticate() throws IOException {
        Map<String, String> form = new LinkedHashMap<>();
        form.put("app_id", APP_ID);
        form.put("app_token", appToken);
        form.put("tel", tel);
        form.put("device_id", deviceId);
        form.put("appversion", appVersion);

        HttpResult result = postForm(BASE_URL + "/api/auth/device", form, null);
        JSONObject json = parseJson(result.body);

        int error = json.optInt("error", 1);
        if (error != 0) {
            throw new IOException("Authentification refusée (code=" + json.optString("code", "INCONNU") + ")");
        }

        String jwt = findString(json, "jwt");
        if (jwt == null || jwt.isEmpty()) {
            throw new IOException("Réponse d'authentification sans JWT");
        }

        cachedJwt = jwt;
        cachedJwtExpiresAtMillis = parseExpiry(json);
        return jwt;
    }

    private void openAccess(String jwt) throws IOException {
        Map<String, String> form = new LinkedHashMap<>();
        form.put("phonenumber", gatePhone);
        form.put("access_id", accessId);

        HttpResult result = postForm(BASE_URL + "/api/access/open/clemobil", form, jwt);

        if (result.statusCode == 401 || result.statusCode == 403) {
            throw new UnauthorizedException();
        }

        JSONObject json = parseJson(result.body);
        int error = json.optInt("error", 1);
        if (error != 0) {
            String code = json.optString("code", "INCONNU");
            if ("TOKEN_EXPIRED".equalsIgnoreCase(code) || "UNAUTHORIZED".equalsIgnoreCase(code)) {
                throw new UnauthorizedException();
            }
            throw new IOException("Ouverture refusée (code=" + code + ")");
        }
    }

    /** Calcule la date d'expiration en millisecondes epoch à partir de expire_at / expire_gmt_at. */
    private long parseExpiry(JSONObject json) {
        String raw = findString(json, "expire_at");
        if (raw == null) {
            raw = findString(json, "expire_gmt_at");
        }
        if (raw != null) {
            try {
                long epochSeconds = Long.parseLong(raw.trim());
                // Heuristique : certaines API renvoient des secondes, d'autres des millisecondes.
                long epochMillis = epochSeconds > 10_000_000_000L ? epochSeconds : epochSeconds * 1000L;
                if (epochMillis > System.currentTimeMillis()) {
                    return epochMillis;
                }
            } catch (NumberFormatException ignored) {
                // Format inattendu : on retombe sur la durée par défaut ci-dessous.
            }
        }
        return System.currentTimeMillis() + DEFAULT_CACHE_DURATION_MILLIS;
    }

    /** Recherche récursive d'une clé string dans un JSON de forme inconnue (objet ou tableau imbriqué). */
    private static String findString(Object node, String key) {
        if (node instanceof JSONObject) {
            JSONObject obj = (JSONObject) node;
            Object direct = obj.opt(key);
            if (direct instanceof String) {
                return (String) direct;
            }
            java.util.Iterator<String> keys = obj.keys();
            while (keys.hasNext()) {
                String found = findString(obj.opt(keys.next()), key);
                if (found != null) {
                    return found;
                }
            }
        } else if (node instanceof JSONArray) {
            JSONArray array = (JSONArray) node;
            for (int i = 0; i < array.length(); i++) {
                String found = findString(array.opt(i), key);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static JSONObject parseJson(String body) throws IOException {
        try {
            return new JSONObject(body);
        } catch (Exception e) {
            throw new IOException("Réponse serveur illisible: " + e.getMessage());
        }
    }

    private static final class HttpResult {
        final int statusCode;
        final String body;

        HttpResult(int statusCode, String body) {
            this.statusCode = statusCode;
            this.body = body;
        }
    }

    /** Signal interne : le JWT utilisé a été refusé, il faut en obtenir un nouveau. */
    private static final class UnauthorizedException extends IOException {
    }

    private static HttpResult postForm(String url, Map<String, String> fields, String bearerJwt) throws IOException {
        StringBuilder body = new StringBuilder();
        for (Map.Entry<String, String> entry : fields.entrySet()) {
            if (body.length() > 0) {
                body.append('&');
            }
            body.append(URLEncoder.encode(entry.getKey(), "UTF-8"))
                    .append('=')
                    .append(URLEncoder.encode(entry.getValue() == null ? "" : entry.getValue(), "UTF-8"));
        }
        byte[] bodyBytes = body.toString().getBytes(StandardCharsets.UTF_8);

        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(TIMEOUT_MILLIS);
            connection.setReadTimeout(TIMEOUT_MILLIS);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
            connection.setRequestProperty("Content-Length", String.valueOf(bodyBytes.length));
            if (bearerJwt != null) {
                connection.setRequestProperty("Authorization", "Bearer " + bearerJwt);
            }

            try (OutputStream out = connection.getOutputStream()) {
                out.write(bodyBytes);
            }

            int statusCode = connection.getResponseCode();
            InputStream stream = statusCode >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String responseBody = readStream(stream);
            return new HttpResult(statusCode, responseBody);
        } finally {
            connection.disconnect();
        }
    }

    private static String readStream(InputStream stream) throws IOException {
        if (stream == null) {
            return "";
        }
        StringBuilder result = new StringBuilder();
        byte[] buffer = new byte[4096];
        int read;
        try {
            while ((read = stream.read(buffer)) != -1) {
                result.append(new String(buffer, 0, read, StandardCharsets.UTF_8));
            }
        } finally {
            stream.close();
        }
        return result.toString();
    }

    private void postSuccess(Callback<Void> callback, Void value) {
        mainHandler.post(() -> callback.onSuccess(value));
    }

    private void postError(Callback<Void> callback, Exception error) {
        mainHandler.post(() -> callback.onError(error));
    }
}
