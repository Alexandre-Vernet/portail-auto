# Étape 1 — Capturer la requête d'ouverture Intratone

Objectif : voir en clair l'appel HTTPS que l'app Intratone Android envoie quand
on ouvre le portail (URL, méthode, en-têtes, jeton, corps).

## Principe

On place un **proxy d'interception** entre le téléphone et Internet. Pour lire
le HTTPS, le téléphone doit faire confiance au **certificat CA** du proxy.

```
Téléphone Android  →  Proxy (PC, HTTPS déchiffré)  →  Internet / Intratone
```

## Outils possibles

| Outil          | Avantage                                   | Pour qui |
|----------------|--------------------------------------------|----------|
| **HTTP Toolkit** | Le plus simple, interception Android guidée | Recommandé pour démarrer |
| **mitmproxy**  | Scriptable, gratuit, puissant              | À l'aise en ligne de commande |
| **Charles / Proxyman** | GUI confortable                      | Alternative |

## Chemin retenu

- **Appareil** : téléphone Android **non rooté**.
- **Outil** : **HTTP Toolkit** (embarque son propre ADB, rien d'autre à installer).
- **Connexion** : **USB + débogage USB** activé → interception « Android device
  via ADB ».

Première tentative : capture directe. Beaucoup d'apps font confiance au
certificat utilisateur et seront lisibles immédiatement. Si l'app Intratone
refuse (pinning ou pas de confiance au CA user), on passe au **plan B : repatch
de l'APK** avec `apk-mitm` (voir plus bas), seule voie sans root.

## Procédure (HTTP Toolkit, chemin recommandé)

1. Installer **HTTP Toolkit** sur le PC (Windows).
2. Dans HTTP Toolkit, choisir **Android device via ADB** (téléphone branché en
   USB, débogage USB activé) ou **Android device via WiFi** (proxy manuel).
3. Suivre l'installation du **certificat CA** proposée.
4. Lancer l'app Intratone, **ouvrir le portail**, repérer la requête dans la
   liste (filtrer par domaine Intratone).
5. Noter : **URL complète**, **méthode**, **en-têtes** (surtout `Authorization`
   / cookie / token), **corps** de la requête et de la réponse.

## Plan B : repatch de l'APK (si pinning / CA user refusé, sans root)

1. Récupérer l'APK d'Intratone installé sur le téléphone (ex. via `adb` :
   `adb shell pm path com.intratone...` puis `adb pull`), ou un APK/XAPK fiable.
2. `npx apk-mitm mon-app.apk` → produit un APK repatché qui accepte les CA user
   et désactive le network-security-config/pinning courant.
3. Désinstaller l'app officielle, installer l'APK patché, refaire la capture.
4. Si l'app a un pinning fort non neutralisé par `apk-mitm`, passer à Frida
   (nécessite root ou injection gadget) — on verra à ce moment-là.

## Obstacle n°1 : Certificate pinning

Si l'app Intratone **épingle** son certificat, le proxy verra la connexion mais
**pas le contenu déchiffré** (erreur TLS côté app, ou requêtes vides).

Contournements (sur NOTRE appareil uniquement) :

- **Android 7+ sans root** : une app n'approuve pas les CA « user » par défaut.
  Il faut soit un appareil **rooté** (certificat en CA système), soit **repatcher
  l'APK** (ex. `apk-mitm`, ou Objection/Frida gadget injecté).
- **Appareil rooté** : installer le CA en système + **Frida** avec un script
  anti-pinning (`frida-multiple-unpinning`) — méthode la plus fiable.
- **Émulateur** : un AVD *sans* Google Play (image AOSP) est rootable facilement
  (`adb root`), pratique si l'app accepte de tourner dessus.

## Obstacle n°2 : Jeton expirant

La requête d'ouverture contient probablement un token de session qui expire. Il
faudra aussi capturer le **login** et le **refresh** du token, pas seulement
l'appel final. On documentera ce flux ici.

## Journal de capture

> Les captures brutes vont dans `captures/` (ignoré par git). Ici on ne consigne
> que les éléments **anonymisés** (structure, noms d'en-têtes, format), jamais
> les tokens réels.

- **Interception HTTP Toolkit + ADB OK** (téléphone détecté, CA installé), mais
  l'app « My Intratone » affiche « erreur réseau, vous n'avez pas accès à
  internet » dès que le proxy est actif, et fonctionne normalement sans.
  → Symptôme typique d'un refus du certificat du proxy (CA « user » non
  approuvé par l'app, ou pinning). **On passe au plan B (apk-mitm).**
- App identifiée : paquet `com.cogelec.notificationpush` (Cogelec = éditeur
  d'Intratone), v4.8.0, targetSdk 36, téléphone sous Android 16. APK **split**
  (base + `config.arm64_v8a`, `config.en`, `config.fr`, `config.xxhdpi`).
- APK récupérés via `adb pull` dans `captures/apk-original/` (ignoré par git).
- Prérequis plan B : Node OK (v24) ; Java manquant → installé
  (`winget install EclipseAdoptium.Temurin.21.JDK`).
- Repatch : les 5 APK zippés en `.apks`, puis
  `npx apk-mitm captures/apk-bundle/intratone.apks`. Résultat : network security
  config remplacée, pinning désactivé (patch `HostnameVerifier#verify`), tous
  les APK re-signés avec la clé debug. Attention : apk-mitm écrit ses `logs/`
  dans le dossier courant (à supprimer, non ignoré par git).
- Installation : app officielle désinstallée (perte de session → re-login),
  puis `adb install-multiple` des 5 APK patchés (`captures/apk-patched/`).
  Install OK.
- Capture réussie : URL, JWT, body (`phonenumber`, `access_id`) récupérés sur
  `POST /api/access/open/clemobil` (host `sip.intratone.info`). Rejouée avec
  succès (portail ouvert). Endpoint confirmé par le code décodé :
  `AccessApiService.openApnAccessOnAPI`, `@FormUrlEncoded @POST
  "api/access/open/clemobil"`, champs `phonenumber` / `access_id`.
  **`phonenumber` = numéro de téléphone DU PORTAIL**, à ne pas confondre avec
  le champ `tel` de `api/auth/device` (numéro PERSONNEL de l'utilisateur).

## Renouvellement du JWT

Le JWT capturé est à durée de vie courte (~qq jours). `/api/access/refresh`
n'a **rien à voir avec l'auth** : c'est `AccessApiService.refreshFavoriteOnAPI`,
qui prend une liste d'IDs de favoris et répond `FLATS_LIST_EMPTY` si on envoie
une liste vide — d'où la confusion avec une erreur de token.

Le vrai mécanisme trouvé en décompilant `base.apk` (apktool) :

- **Intercepteur réseau** (`fc/a` / `la/a` dans le code obfusqué) : lit le JWT
  stocké en local (`SharedPreferences`, clé `jwt`) et l'ajoute en
  `Authorization: Bearer <jwt>` sur **toutes** les requêtes. Il ne le
  renouvelle jamais lui-même.
- **Renouvellement réel** : `AuthApi.authDevice`,
  `@FormUrlEncoded @POST "api/auth/device"` (donc
  `https://sip.intratone.info/api/auth/device`), appelé au lancement de l'app.
  Corps envoyé (`AuthParams.toHashMap()`) :
  - `app_id` = `app_apisip_android` (constante, identique pour tous les
    utilisateurs de l'app — trouvée en dur dans le code)
  - `app_token` = secret applicatif constant trouvé en dur dans le code
    (**sensible, ne JAMAIS committer** — à stocker dans un `.env` ignoré par
    git ; voir chat pour la valeur réelle)
  - `tel` = numéro de téléphone PERSONNEL de l'utilisateur (≠ `phonenumber`
    de l'appel d'ouverture, qui est celui du portail)
  - `device_id` = `Settings.Secure.ANDROID_ID` du téléphone (stable sauf reset
    usine)
  - `appversion` = version de l'app (ex. `4.8.0`)
  - Réponse (si `error: 0`) : objet avec, entre autres, `jwt`, `expire_at`,
    `expire_gmt_at`. Si le couple `tel`/`device_id` n'est pas reconnu :
    `code: "DEVICE_INVALID"`.
- Le JWT neuf renvoyé par `api/auth/device` est ensuite stocké en local et
  réutilisé par l'intercepteur pour tous les appels suivants
  (`/api/access`, `/api/access/open/clemobil`, etc.).

**Pour notre backend** : reproduire l'appel `POST /api/auth/device` avec les
5 champs ci-dessus permet d'obtenir un JWT frais sans réinstaller/relancer
l'app.

**✅ Validé en conditions réelles** : les 2 appels ont été rejoués en dehors de
l'app (hors ADB/HTTP Toolkit) :
1. `POST /api/auth/device` → renvoie un JWT frais.
2. `POST /api/access/open/clemobil` avec ce JWT en `Authorization: Bearer` →
   ouvre le portail.

Le flux complet (auth + ouverture) est donc reproductible sans l'app
Intratone. C'est la base du futur `backend/` (`POST /open` qui enchaîne ces
deux appels, avec cache du JWT jusqu'à `expire_at`).

### Résultat attendu à remplir

```
POST https://<domaine-intratone>/<chemin>
Headers:
  Authorization: Bearer <REDACTED>
  Content-Type: application/json
Body:
  { ... }
Réponse: 200, { ... }
```
