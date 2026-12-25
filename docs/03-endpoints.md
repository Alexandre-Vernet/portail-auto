# Les endpoints Intratone et la configuration de l'app

Référence unique : quels appels l'app fait, et **comment retrouver chaque
valeur pour remplir `android-auto/local.properties`**.

Tout se passe sur `https://sip.intratone.info`. Les deux appels sont des
`POST` en `application/x-www-form-urlencoded` (pas du JSON).

> Les valeurs ci-dessous sont des **placeholders** (`REDACTED`). Les vraies
> valeurs ne doivent jamais être committées : elles vivent dans
> `android-auto/local.properties` (ignoré par git).

## 1. Authentification — obtenir un JWT

`POST /api/auth/device` — **sans** en-tête `Authorization`.

| Champ | Valeur | Clé `local.properties` |
|---|---|---|
| `app_id` | `app_apisip_android` (constante de l'app officielle) | — (constante `APP_ID` dans `IntratoneClient.java`) |
| `app_token` | secret applicatif, identique pour tous les utilisateurs de l'app | `portail.appToken` |
| `tel` | **votre** numéro de téléphone personnel | `portail.tel` |
| `device_id` | identifiant Android du téléphone enregistré chez Intratone | `portail.deviceId` |
| `appversion` | version de l'app Intratone (ex. `4.8.0`) | — (constante `PORTAIL_APP_VERSION` dans `app/build.gradle`) |

Réponse : JSON avec `error` (`0` = succès). En cas de succès, il contient
notamment `jwt`, `expire_at`, `expire_gmt_at` (le client cherche ces clés
récursivement, sans supposer leur emplacement exact). Le JWT dure quelques
jours.

Exemple (PowerShell, valeurs factices) :

```powershell
curl.exe -X POST https://sip.intratone.info/api/auth/device `
  --data-urlencode "app_id=app_apisip_android" `
  --data-urlencode "app_token=REDACTED" `
  --data-urlencode "tel=REDACTED" `
  --data-urlencode "device_id=REDACTED" `
  --data-urlencode "appversion=4.8.0"
```

Erreur connue : `code: "DEVICE_INVALID"` quand le couple `tel` / `device_id`
n'est pas reconnu par le serveur.

## 2. Ouverture du portail

`POST /api/access/open/clemobil` — avec `Authorization: Bearer <jwt>` (le JWT
du point 1).

| Champ | Valeur | Clé `local.properties` |
|---|---|---|
| `phonenumber` | numéro de téléphone **du portail** (≠ `tel` ci-dessus) | `portail.gatePhone` |
| `access_id` | identifiant de l'accès (le portail) à ouvrir | `portail.accessId` |

Réponse : JSON avec `error` (`0` = ouvert).

```powershell
curl.exe -X POST https://sip.intratone.info/api/access/open/clemobil `
  -H "Authorization: Bearer REDACTED_JWT" `
  --data-urlencode "phonenumber=REDACTED" `
  --data-urlencode "access_id=REDACTED"
```

> **Piège à éviter** : `tel` (auth) est VOTRE numéro, `phonenumber` (ouverture)
> est celui du PORTAIL. Les mélanger est la première erreur que nous avons
> faite.

## Où trouver chaque valeur (→ `local.properties`)

Le plus fiable : **lire les vraies requêtes de l'app Intratone** avec HTTP
Toolkit. Prérequis : l'interception qui a servi à la capture (app Intratone
repatchée avec `apk-mitm`, HTTP Toolkit en mode « Android device via ADB »),
voir `docs/01-capture.md`.

1. Lancez l'interception dans HTTP Toolkit.
2. **Fermez complètement** l'app Intratone (arrêt forcé) puis rouvrez-la :
   elle appelle `/api/auth/device` à chaque lancement.
3. Dans HTTP Toolkit, filtrez sur `intratone` et ouvrez la requête
   `POST …/api/auth/device`, onglet **Request body** : vous y lisez
   `app_token`, `tel`, `device_id` (et vérifiez `app_id`, `appversion`).
4. Dans l'app, ouvrez le portail. Ouvrez la requête
   `POST …/api/access/open/clemobil`, onglet **Request body** : `phonenumber`
   et `access_id`.
5. Recopiez les valeurs **exactement** (même format de numéro : avec ou sans
   indicatif, avec ou sans `+`, tel que l'app l'envoie).

| Clé `local.properties` | Où la lire | Vérification |
|---|---|---|
| `portail.appToken` | corps de `POST /api/auth/device`, champ `app_token` | secret : ne le partagez pas |
| `portail.tel` | corps de `POST /api/auth/device`, champ `tel` | c'est votre numéro personnel |
| `portail.deviceId` | corps de `POST /api/auth/device`, champ `device_id` | voir « device_id » ci-dessous |
| `portail.gatePhone` | corps de `POST /api/access/open/clemobil`, champ `phonenumber` | numéro du portail, pas le vôtre |
| `portail.accessId` | corps de `POST /api/access/open/clemobil`, champ `access_id` | — |

### Cas particuliers

- **`device_id`** : prenez la valeur **de la capture**. Ne la remplacez pas par
  `adb shell settings get secure android_id` sans comparer : depuis Android 8,
  l'`ANDROID_ID` dépend de la signature de l'app, donc l'app Intratone
  repatchée (re-signée) et l'app officielle peuvent envoyer des valeurs
  différentes.
- **`app_id` et `appversion`** : ce sont des constantes dans le code, pas dans
  `local.properties`. Comparez-les à la capture. Si elles diffèrent, modifiez
  `APP_ID` (`IntratoneClient.java`) ou `PORTAIL_APP_VERSION`
  (`app/build.gradle`). La version de l'app installée se lit avec :
  `adb shell dumpsys package com.cogelec.notificationpush | Select-String versionName`.
- **`app_token`** : on peut aussi le retrouver dans le code décompilé de l'APK
  officiel (`apktool`, classe qui construit `AuthParams`), mais la capture est
  plus simple et montre la valeur réellement acceptée par le serveur.

## Remplir `local.properties`

```powershell
cd android-auto
if (-not (Test-Path local.properties)) { Copy-Item local.properties.example local.properties }
notepad local.properties
```

Android Studio crée le fichier avec `sdk.dir` : **ne l'écrasez pas** (le test
ci-dessus ne copie le modèle que si le fichier n'existe pas), ajoutez-y
seulement les 5 clés :

```properties
portail.appToken=<champ app_token de /api/auth/device>
portail.tel=<champ tel de /api/auth/device>
portail.deviceId=<champ device_id de /api/auth/device>
portail.gatePhone=<champ phonenumber de /api/access/open/clemobil>
portail.accessId=<champ access_id de /api/access/open/clemobil>
```

Puis recompiler : `.\gradlew.bat assembleDebug` (voir `docs/02-android-auto.md`).
Une valeur manquante ou `REDACTED` est remplacée au build par
`MISSING_<clé>` : l'app compile mais l'appel échoue avec une erreur visible.

## Si ça ne marche plus

| Symptôme | Cause probable | Action |
|---|---|---|
| `Authentification refusée (code=DEVICE_INVALID)` | `tel` / `device_id` non reconnus (app Intratone réinstallée ou ré-enregistrée, autre téléphone) | refaire la capture (étapes ci-dessus) et mettre à jour `local.properties` |
| `Authentification refusée` avec un autre code | `app_token`, `app_id` ou `appversion` périmés | comparer à une capture récente ; l'app a pu être mise à jour |
| `Ouverture refusée` | `phonenumber` ou `access_id` incorrects, ou JWT refusé | comparer à la capture de l'ouverture |
| `Réponse serveur illisible` | l'API a changé de format | refaire la capture complète |

À vérifier : si la version patchée d'Intratone est remplacée par celle du
Play Store, le `device_id` enregistré côté serveur peut changer. Notre app
envoie celui de `local.properties` ; en cas de `DEVICE_INVALID`, refaire la
capture avec l'app qui fonctionne.

## Autres endpoints vus dans l'app (non utilisés)

Repérés dans le code décompilé, **non testés** :

| Endpoint | Rôle (d'après le nom du code) |
|---|---|
| `GET /api/access` | liste des accès (`getAccesses`) — pourrait donner les `access_id` |
| `POST /api/access/refresh` | rafraîchit la liste des **favoris** (≠ renouvellement du JWT !) ; répond `FLATS_LIST_EMPTY` si la liste envoyée est vide |
| `POST /api/access/bookmark` | enregistre les favoris |
| `POST /api/auth/verify`, `/validate`, `/register`, `/registercodes`, … | inscription d'un appareil (SMS, codes) |
| `GET /api/devices`, `/api/devices/{id}` | gestion des appareils enregistrés |
