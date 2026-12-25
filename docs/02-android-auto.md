# Étape 4 — App Android Auto

Objectif : un bouton « Ouvrir le portail » utilisable depuis l'écran de la
voiture (Android Auto) et, à défaut, depuis le téléphone.

## Décision : pas de backend

Voir `CLAUDE.md` → Décisions techniques. En résumé : l'app n'étant jamais
publiée (sideload personnel), rien n'empêche qu'elle parle directement à
l'API Intratone. Elle reproduit les deux appels validés à l'étape 3
(`docs/01-capture.md`).

## Structure du projet (`android-auto/`)

```
android-auto/
  settings.gradle, build.gradle, gradle.properties   — config Gradle (racine)
  gradlew, gradlew.bat, gradle/wrapper/              — wrapper Gradle 8.9
  local.properties.example                            — modèle de config (secrets)
  app/
    build.gradle                                      — module app, lit local.properties
    src/main/
      AndroidManifest.xml
      java/com/avernet/portailauto/
        IntratoneClient.java    — les 2 appels HTTP (auth + ouverture), cache JWT
        ClientFactory.java      — singleton partagé téléphone/voiture
        GateState.java          — états du bouton (IDLE/LOADING/SUCCESS/ERROR), partagés
        MainActivity.java       — écran téléphone (grand bouton rond + ligne d'état)
        car/
          PortailCarAppService.java  — point d'entrée Android Auto
          PortailSession.java
          PortailScreen.java         — écran voiture (MessageTemplate + bouton)
      res/
        xml/automotive_app_desc.xml  — déclare la capacité Car App "template"
        drawable/ic_state_*.xml      — icônes du bouton (repos / succès / échec)
        layout/activity_main.xml     — layout de l'écran TÉLÉPHONE uniquement
        values/, mipmap-anydpi-v26/
```

## Interface

- **Écran voiture : pas de XML.** C'est Android Auto qui dessine l'écran ; l'app
  décrit un *template* en Java (`PortailScreen.buildTemplate()`) : un
  **`MessageTemplate`** (message centré = ligne d'état, icône d'état, un bouton
  d'action principal « Ouvrir le portail » dont la couleur suit l'état). On ne
  contrôle ni la disposition, ni les polices, ni le fond.
- **Gabarit choisi : `MessageTemplate`**, après comparaison dans le simulateur
  (DHU) avec `GridTemplate` (grand bouton rond dans une grille) et
  `PaneTemplate` (fiche avec image + bouton). Préféré visuellement.
  La grille reste dans l'historique git (commit `8100971`). Attention : pour la
  catégorie IOT la doc recommande `GridTemplate` ; `MessageTemplate` est
  accepté par le DHU mais **pas encore vérifié dans une vraie voiture**. Si une
  unité centrale le refusait (écran d'erreur générique), revenir à la grille.
- **Écran téléphone** : vraies vues Android (`activity_main.xml`).
- **États** (`GateState`), identiques des deux côtés : bleu au repos, spinner
  pendant l'appel, vert + coche après l'ouverture, rouge + « ! » après un
  échec ; retour au repos après 5 s. Les icônes sont des vecteurs aux couleurs
  en dur (l'hôte Android Auto les charge hors du thème de l'app).
- **Templates disponibles** (Car App Library 1.8.0, `androidx.car.app.model`) :
  `GridTemplate`, `ListTemplate`, `PaneTemplate`, `MessageTemplate`,
  `LongMessageTemplate`, `TabTemplate`, `SectionedItemTemplate`,
  `SearchTemplate`, `SignInTemplate` ; plus navigation/cartes, appels et
  média. Pour la catégorie IOT, la doc officielle recommande `GridTemplate`
  sans lister les autres templates autorisés : à tester dans le DHU avant
  d'en adopter un autre (l'hôte rejette un template interdit par l'écran
  d'erreur générique).

## Configuration (secrets)

1. Copier `android-auto/local.properties.example` en
   `android-auto/local.properties` (déjà ignoré par git).
2. Remplir les 5 valeurs : `portail.appToken`, `portail.tel`,
   `portail.deviceId`, `portail.gatePhone`, `portail.accessId` — origine de
   chacune détaillée dans `docs/01-capture.md`.
   **Attention, deux numéros de téléphone distincts** :
   - `portail.tel` = le numéro PERSONNEL de l'utilisateur, envoyé uniquement
     à `/api/auth/device` (champ `tel`).
   - `portail.gatePhone` = le numéro DU PORTAIL, envoyé uniquement à
     `/api/access/open/clemobil` (champ `phonenumber`).
3. Android Studio ajoutera automatiquement `sdk.dir` au même fichier à la
   première synchronisation.

Ces valeurs sont injectées dans `BuildConfig` au build (`app/build.gradle`),
jamais écrites en dur dans le code versionné.

## Logique HTTP (`IntratoneClient`)

Reproduit exactement le flux validé manuellement :

1. `POST https://sip.intratone.info/api/auth/device` (form-urlencoded :
   `app_id`, `app_token`, `tel`, `device_id`, `appversion`) → JWT + date
   d'expiration, mis en cache en mémoire.
2. `POST https://sip.intratone.info/api/access/open/clemobil`
   (form-urlencoded : `phonenumber` = numéro du portail, PAS le numéro
   personnel ; `access_id`), `Authorization: Bearer
   <jwt>` → ouvre le portail.

Le JWT est réutilisé tant qu'il n'est pas proche de son expiration ; en cas
de 401/403 sur l'ouverture, un seul réauth + retry automatique.

## Catégorie Car App Library : IOT

Trois déclarations, chacune à un endroit précis du projet :

- `res/xml/automotive_app_desc.xml` déclare la capacité **`template`** :
  `<uses name="template" />`. Obligatoire pour toute app Car App Library.
- Le `CarAppService` déclare la catégorie dans son intent-filter :
  `<category android:name="androidx.car.app.category.IOT" />`.
- `androidx.car.app.minCarApiLevel` = 6 (niveau requis par l'IOT, catégorie
  ajoutée en Car App Library 1.3.0) dans un `<meta-data>` **de `<application>`**.

La catégorie IOT est faite pour ce cas d'usage (contrôler un équipement
connecté depuis la voiture) ; `GridTemplate` est le template recommandé par
la doc, mais l'écran utilise `MessageTemplate` (voir « Interface »). Bibliothèque : `androidx.car.app` **1.8.0**. Sources :
developer.android.com/training/cars/apps/auto et /iot.

### Pièges rencontrés (à ne pas refaire)

Trois erreurs successives de déclaration, toutes silencieuses côté
logs, ont fait que l'app était soit invisible, soit affichait « Portail Auto
a rencontré une erreur inattendue » dans Android Auto :

1. **`<uses name="iot" />` dans `automotive_app_desc.xml`** → valeur non
   reconnue, l'app n'apparaissait pas du tout. Bonne valeur : `template`.
2. **`minCarApiLevel` dans `<service>`** → l'app apparaissait mais plantait à
   l'ouverture. La bibliothèque lit cette valeur via les métadonnées de
   l'*application*, ne la trouve pas et répond `getAppInfo onFailure` à
   l'hôte, sans aucune exception visible dans l'app. Bon endroit :
   `<application>`.
3. **Référence de thème `?attr/colorControlNormal` dans l'icône
   (ancienne `ic_gate.xml`, remplacée depuis par `ic_state_*.xml`)** : non
   résolue par l'hôte, qui charge l'icône hors du thème de l'app. Les icônes
   utilisent maintenant des couleurs fixes.
   (Corrigé de façon préventive pendant le diagnostic ; l'échec réel venait
   du point 2.)

Autre piège évité : un gabarit en état « chargement » (`GridItem`,
`MessageTemplate`, `Pane`) ne doit porter ni image/icône ni action, sinon la bibliothèque lève une exception au premier appui.

### Méthode de diagnostic

L'hôte n'affiche qu'un écran d'erreur générique et le tampon `crash` reste
vide. Ce qui a permis de trouver la cause :

```powershell
adb shell setprop log.tag.CarApp DEBUG      # logs détaillés de la bibliothèque
adb logcat -c                               # repartir d'un tampon vide
# relancer l'app dans le DHU, puis :
adb logcat -d -s CarApp --pid=<pid de l'app>
adb logcat -d -s PortailAuto                # logs du cycle de vie de l'app
```

Chercher `Dispatching call … onFailure to host` : le nom de l'appel indique
à quelle étape l'échange avec l'hôte casse (`getAppInfo` = problème de
manifeste ; `getTemplate` = problème dans `onGetTemplate`).
`PortailCarAppService`, `PortailSession` et `PortailScreen` journalisent
chaque étape (étiquette `PortailAuto`).

## Tester sans voiture : Desktop Head Unit (DHU)

Simule l'écran de la voiture sur le PC, via le téléphone branché en USB.

- **Installation** (déjà faite) : archive `desktop-head-unit-windows-x64_r02.1.zip`
  téléchargée depuis `dl.google.com` (SHA-1 vérifié contre
  `repository2-3.xml`), extraite dans
  `%LOCALAPPDATA%\Android\Sdk\extras\google\auto\`.
  Alternative équivalente : SDK Manager d'Android Studio → SDK Tools →
  « Android Auto Desktop Head Unit Emulator ».
- **Sur le téléphone**, une seule fois : Android Auto → mode développeur
  (10 appuis sur « Version ») → « Sources inconnues » cochée.
- **À chaque session** :
  1. Téléphone en USB, débogage USB actif.
  2. Android Auto → menu ⋮ → « Démarrer le serveur de l'unité centrale »
     (une notification apparaît).
  3. Sur le PC : `android-auto\scripts\start-dhu.ps1` (fait
     `adb forward tcp:5277 tcp:5277` puis lance le DHU).
- **Logs** pour comprendre un échec : `adb logcat | Select-String
  "CarApp|gearhead|portailauto"`.

## Prérequis pour compiler

- **Android Studio** installé (SDK Android dans
  `%LOCALAPPDATA%\Android\Sdk`, platform 35).
- JDK 17+ (Java 21 Temurin installé) ; AGP 8.7.3, Gradle 8.9 (wrapper).
- Remplir `local.properties` (voir ci-dessus) avant de lancer un build, sinon
  les champs `BuildConfig` contiendront `MISSING_<nom_du_champ>` et les
  appels échoueront proprement (erreur visible, pas de secret vide envoyé).

Compiler et installer en ligne de commande (PowerShell, depuis `android-auto/`) :

```powershell
.\gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

L'APK produit contient les secrets en clair (`BuildConfig`) : ne pas le
partager (`*.apk` est ignoré par git).

## État

- [x] Compilation OK.
- [x] Installation sur le téléphone, ouverture du portail depuis l'écran
  téléphone : **fonctionne**.
- [x] Écran voiture (via le Desktop Head Unit) : **fonctionne**, le bouton
  s'affiche et ouvre le portail.
- [ ] Test dans la vraie voiture (le DHU simule l'écran, pas les spécificités
  d'une unité centrale réelle ; le mode développeur d'Android Auto avec
  « Sources inconnues » doit être actif sur le téléphone).
- [ ] Une fois validé en voiture : désinstaller l'app Intratone patchée
  (`apk-mitm`), réinstaller la version officielle du Play Store, et retirer
  le certificat CA de HTTP Toolkit du téléphone.
