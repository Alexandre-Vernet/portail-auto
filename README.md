# Portail Auto

Ouvrir à distance un portail piloté par **Intratone**, depuis une application
**Android Auto** (un gros bouton sur l'écran de la voiture).

## Contexte

- Le portail est actuellement ouvert via l'application mobile **Intratone**
  (interphone/contrôle d'accès GSM de Cogelis).
- Objectif final : reproduire la requête réseau déclenchée par l'app Intratone
  pour pouvoir l'envoyer depuis notre propre app Android Auto.
- Usage strictement personnel : notre propre compte, notre propre portail,
  nos propres appareils.

## Architecture retenue

```
App Android Auto  →  API Intratone (sip.intratone.info)
   (bouton)
```

Pas de backend intermédiaire : l'app parle directement à l'API Intratone.
Elle n'est jamais publiée (sideload personnel uniquement), donc les secrets
qu'elle embarque ne sont exposés qu'à nous-mêmes. Voir « Décision : pas de
backend » ci-dessous et `CLAUDE.md`.

## Les deux endpoints

L'app reproduit exactement ce que fait l'app « My Intratone ». Tout se passe sur
`https://sip.intratone.info`, en `POST` `application/x-www-form-urlencoded` :

| # | Endpoint | Rôle | Champs envoyés |
|---|---|---|---|
| 1 | `POST /api/auth/device` | obtient un **JWT** (valable quelques jours) | `app_id`, `app_token`, `tel`, `device_id`, `appversion` |
| 2 | `POST /api/access/open/clemobil` + `Authorization: Bearer <jwt>` | **ouvre le portail** | `phonenumber`, `access_id` |

Attention : `tel` (appel 1) est **votre** numéro, `phonenumber` (appel 2) est
celui **du portail**. L'app enchaîne les deux et garde le JWT en cache jusqu'à
son expiration. Détail des champs, exemples `curl`, codes d'erreur :
[`docs/03-endpoints.md`](docs/03-endpoints.md).

## Mise en route

### 1. Retrouver les valeurs

Il faut 5 valeurs, à lire dans les requêtes réelles de l'app Intratone avec
HTTP Toolkit (mise en place de la capture : [`docs/01-capture.md`](docs/01-capture.md)) :

1. Interception active, **arrêtez de force puis relancez** l'app Intratone : elle
   appelle `/api/auth/device` à chaque lancement.
2. Ouvrez la requête `POST …/api/auth/device` → onglet *Request body* : relevez
   `app_token`, `tel`, `device_id`.
3. Ouvrez le portail dans l'app, puis la requête `POST …/api/access/open/clemobil`
   → *Request body* : relevez `phonenumber`, `access_id`.
4. Recopiez chaque valeur **exactement** comme l'app l'envoie (format du numéro
   compris).

### 2. Les définir dans `local.properties`

`android-auto/local.properties` est ignoré par git. Android Studio le crée avec
la ligne `sdk.dir=…` : **ne l'écrasez pas**, ajoutez-y simplement les 5 lignes
ci-dessous (modèle dans `local.properties.example`).

```powershell
cd android-auto
if (-not (Test-Path local.properties)) { Copy-Item local.properties.example local.properties }
notepad local.properties
```

| Clé `local.properties` | Champ de la requête | Requête |
|---|---|---|
| `portail.appToken` | `app_token` | `/api/auth/device` |
| `portail.tel` | `tel` (votre numéro) | `/api/auth/device` |
| `portail.deviceId` | `device_id` | `/api/auth/device` |
| `portail.gatePhone` | `phonenumber` (numéro du portail) | `/api/access/open/clemobil` |
| `portail.accessId` | `access_id` | `/api/access/open/clemobil` |

`app_id` et `appversion` sont des constantes du code : comparez-les à votre
capture (voir `docs/03-endpoints.md`). Ne committez jamais `local.properties`.

### 3. Compiler, installer, tester

```powershell
cd android-auto
.\gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

Ouvrez « Portail Auto » sur le téléphone et appuyez sur le bouton. Pour l'écran
voiture sans voiture (Desktop Head Unit) et le mode développeur d'Android Auto,
voir [`docs/02-android-auto.md`](docs/02-android-auto.md).

## Feuille de route

1. **[FAIT] Capture de la requête** — intercepter et visualiser l'appel HTTP
   que fait l'app Intratone Android lors de l'ouverture du portail.
2. **[FAIT] Analyse** : URL, méthode, en-têtes, jeton d'auth, corps, flux de
   login/refresh.
3. **[FAIT] Replay manuel** (hors app) pour valider qu'on peut ouvrir sans l'app.
4. **[FAIT] App Android Auto** (`android-auto/`, Java, Car App Library,
   catégorie IOT) appelant directement l'API Intratone.
5. **[FAIT]** Compiler, configurer `local.properties`, installer sur le
   téléphone, tester : ouverture OK depuis le téléphone et depuis l'écran
   voiture simulé (Desktop Head Unit).
6. **[À FAIRE]** Test dans la vraie voiture.
7. **[À FAIRE]** Remplacer l'app Intratone patchée (`apk-mitm`) par la version
   officielle du Play Store, et retirer le certificat CA de HTTP Toolkit du
   téléphone.

## État actuel

- **Étapes 1 à 5 terminées.** Chemin retenu : téléphone **non rooté** +
  **HTTP Toolkit** + **USB/ADB** ; pinning rencontré → repatch APK via
  `apk-mitm` (plan B), qui a fonctionné.
- Flux complet identifié et **validé en rejouant les requêtes hors app** (voir
  « Les deux endpoints » ; historique du reverse engineering, anonymisé, dans
  `docs/01-capture.md`).
- **App Android Auto fonctionnelle** dans `android-auto/` : projet Gradle/Java,
  Car App Library 1.8.0 (catégorie IOT, écran voiture en `MessageTemplate` avec
  bouton d'ouverture) + écran téléphone. Les secrets sont dans
  `android-auto/local.properties` (modèle : `local.properties.example`).
  Détails, pièges rencontrés et méthode de diagnostic dans
  `docs/02-android-auto.md`.
- **Test sans voiture** : Desktop Head Unit (`android-auto/scripts/start-dhu.ps1`),
  procédure dans `docs/02-android-auto.md`.
- **Reste à faire** : test dans la vraie voiture, puis retour à l'app Intratone
  officielle (voir feuille de route).

## Décision : pas de backend

Abandonné au profit d'un appel direct app → API Intratone (voir
`CLAUDE.md` → Décisions techniques pour le détail du raisonnement). En bref :
l'app n'est jamais publiée, donc l'argument « pas de secret dans l'app »
ne s'applique pas ici, et un serveur intermédiaire n'apporterait rien pour un
usage strictement personnel.

## Avertissements

- L'automatisation n'est pas prévue par les CGU Intratone ; sans garantie de
  stabilité (l'API peut changer).
- Obstacles techniques attendus : **certificate pinning** et **jetons expirants**
  (voir `docs/01-capture.md` pour le mécanisme de renouvellement).
- Ne jamais committer de secrets (identifiants, tokens, APK,
  `android-auto/local.properties`). Voir `.gitignore`.
