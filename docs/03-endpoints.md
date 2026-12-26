# Les endpoints Intratone et la configuration de l'app

Référence unique : quels appels l'app fait, et **comment retrouver chaque
valeur à saisir dans l'écran « Réglages » de l'app**.

Tout se passe sur `https://sip.intratone.info`. Les deux appels sont des
`POST` en `application/x-www-form-urlencoded` (pas du JSON).

> Les valeurs ci-dessous sont des **placeholders** (`REDACTED`). Les vraies
> valeurs ne doivent jamais être committées : elles vivent dans
> l'écran « Réglages » de l'app (stockées sur le téléphone, jamais dans le build).

## 1. Authentification — obtenir un JWT

`POST /api/auth/device` — **sans** en-tête `Authorization`.

| Champ | Valeur | Clé (Réglages) |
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

| Champ | Valeur | Clé (Réglages) |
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

## Où trouver chaque valeur (→ Réglages de l'app)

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

| Clé (Réglages) | Où la lire | Vérification |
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
  les Réglages. Comparez-les à la capture. Si elles diffèrent, modifiez
  `APP_ID` (`IntratoneClient.java`) ou `PORTAIL_APP_VERSION`
  (`app/build.gradle`). La version de l'app installée se lit avec :
  `adb shell dumpsys package com.cogelec.notificationpush | Select-String versionName`.
- **`app_token`** : on peut aussi le retrouver dans le code décompilé de l'APK
  officiel (`apktool`, classe qui construit `AuthParams`), mais la capture est
  plus simple et montre la valeur réellement acceptée par le serveur.

## Saisir les valeurs dans l'app

Les 5 valeurs ne sont plus dans `local.properties` ni compilées : elles se
saisissent **dans l'app, écran « Réglages »** (voir `docs/02-android-auto.md`).
Les noms ci-dessous sont aussi les clés reconnues par le bouton « Coller depuis
le presse-papiers » : copiez ces 5 lignes (avec les vraies valeurs) sur le
téléphone, collez, vérifiez, enregistrez.

```properties
portail.appToken=<champ app_token de /api/auth/device>
portail.tel=<champ tel de /api/auth/device>
portail.deviceId=<champ device_id de /api/auth/device>
portail.gatePhone=<champ phonenumber de /api/access/open/clemobil>
portail.accessId=<champ access_id de /api/access/open/clemobil>
```

Si une valeur manque, l'ouverture échoue avec « Réglages incomplets ».

## Si ça ne marche plus

| Symptôme | Cause probable | Action |
|---|---|---|
| `Authentification refusée (code=DEVICE_INVALID)` | `tel` / `device_id` non reconnus (app Intratone réinstallée ou ré-enregistrée, autre téléphone) | refaire la capture (étapes ci-dessus) et mettre à jour les Réglages de l'app |
| `Authentification refusée (code=API_AUTHFAILED)` | enregistrement de l'appareil invalidé, typiquement après installation de l'app Play Store | réinstaller les APK patchés et se reconnecter (voir l'incident ci-dessous) |
| `Authentification refusée` avec un autre code | `app_token`, `app_id` ou `appversion` périmés | comparer à une capture récente ; l'app a pu être mise à jour |
| `Ouverture refusée` | `phonenumber` ou `access_id` incorrects, ou JWT refusé | comparer à la capture de l'ouverture |
| `Réponse serveur illisible` | l'API a changé de format | refaire la capture complète |

### Incident du 26/12/2026 : `API_AUTHFAILED` après réinstallation du Play Store

Réinstaller l'app Intratone **du Play Store** a fait échouer notre
authentification avec :

```json
{ "error": 1, "state": "error", "code": "API_AUTHFAILED",
  "message": "L'authentification a échouée" }
```

(`API_AUTHFAILED` n'est géré nulle part dans l'app : c'est une réponse
serveur générique, différente de `DEVICE_INVALID`.)

- **Cause** : l'enregistrement de l'appareil côté serveur a été invalidé par
  l'installation de la version Play Store (signature Cogelec, donc autre
  `ANDROID_ID`, donc autre `device_id`). Le `device_id` saisi dans les Réglages
  est celui de l'APK **patché** (signé avec la clé debug d'apk-mitm).
- **Correctif** : `adb uninstall com.cogelec.notificationpush` puis
  `adb install-multiple` des 5 APK de `captures/apk-patched/` (les 5 `.apk`,
  pas les `.idsig`), puis reconnexion dans l'app patchée. Les valeurs
  (`device_id`, `access_id`, …) sont **restées identiques** : les Réglages
  n'ont pas changé et l'auth est repassée à `error=0`.
- **Pourquoi les valeurs sont identiques** : l'`ANDROID_ID` dépend de la clé de
  signature, et on a réinstallé les mêmes APK patchés (même clé). Ne **pas**
  relancer `apk-mitm` : réutiliser `captures/apk-patched/` tel quel.
- **Règle** : ne plus installer ni ouvrir la version Play Store tant que
  l'app Android Auto doit fonctionner. Chaque aller-retour entre les deux
  versions invalide l'enregistrement de l'autre (un seul appareil actif).
- **Pourquoi pas de capture de l'app Play Store** : sans root, elle refuse le
  CA de HTTP Toolkit (voir `docs/01-capture.md`) et son `device_id` n'est pas
  lisible.

## Autres endpoints vus dans l'app (non utilisés)

Repérés dans le code décompilé, **non testés** :

| Endpoint | Rôle (d'après le nom du code) |
|---|---|
| `GET /api/access` | liste des accès (`getAccesses`) — pourrait donner les `access_id` |
| `POST /api/access/refresh` | rafraîchit la liste des **favoris** (≠ renouvellement du JWT !) ; répond `FLATS_LIST_EMPTY` si la liste envoyée est vide |
| `POST /api/access/bookmark` | enregistre les favoris |
| `POST /api/auth/verify`, `/validate`, `/register`, `/registercodes`, … | inscription d'un appareil (SMS, codes) |
| `GET /api/devices`, `/api/devices/{id}` | gestion des appareils enregistrés |
