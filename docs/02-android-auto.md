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
  local.properties.example                            — modèle (sdk.dir + signature release)
  app/
    build.gradle                                      — module app, lit la signature release
    src/main/
      AndroidManifest.xml
      java/com/avernet/portailauto/
        IntratoneClient.java    — les 2 appels HTTP (auth + ouverture), cache JWT
        ClientFactory.java      — singleton partagé téléphone/voiture (reconstruit si les Réglages changent)
        AppConfig.java          — les 5 valeurs personnelles (préférences privées)
        SettingsActivity.java   — écran « Réglages » (saisie + import presse-papiers)
        GateState.java          — états du bouton (IDLE/LOADING/SUCCESS/ERROR), partagés
        MainActivity.java       — écran téléphone (grand bouton rond + ligne d'état)
        car/
          PortailCarAppService.java  — point d'entrée Android Auto
          PortailSession.java
          PortailScreen.java         — écran voiture (MessageTemplate + bouton)
      res/
        xml/automotive_app_desc.xml  — déclare la capacité Car App "template"
        drawable/ic_state_*.xml      — icônes du bouton (repos / succès / échec)
        drawable/ic_launcher_*.xml   — icône de l'app (fond, premier plan, monochrome)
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

Depuis le passage à Google Play, les 5 valeurs personnelles ne sont **plus
compilées** : elles se saisissent dans l'app, écran **« Réglages »**
(`SettingsActivity`, ouvert automatiquement au premier lancement, ou via le
bouton « Réglages » de l'écran principal). Elles sont stockées dans les
préférences privées de l'app (`AppConfig`), pas sauvegardées (`allowBackup=false`).

Valeurs : `portail.appToken`, `portail.tel`, `portail.deviceId`,
`portail.gatePhone`, `portail.accessId` — origine de chacune dans
`docs/03-endpoints.md`.
**Attention, deux numéros de téléphone distincts** :
- `portail.tel` = le numéro PERSONNEL de l'utilisateur, envoyé uniquement
  à `/api/auth/device` (champ `tel`).
- `portail.gatePhone` = le numéro DU PORTAIL, envoyé uniquement à
  `/api/access/open/clemobil` (champ `phonenumber`).

Pour éviter de retaper des valeurs longues : copier les 5 lignes
`portail.xxx=valeur` dans le presse-papiers du téléphone, puis « Coller depuis
le presse-papiers » dans Réglages, vérifier, « Enregistrer ». Si une valeur
manque, l'ouverture échoue avec « Réglages incomplets ».

Vérification faite après le changement : le `.aab` de release et l'APK debug ne
contiennent **aucune** des 5 valeurs (recherche binaire après extraction).
`local.properties` ne contient plus que `sdk.dir` et les clés `release.*`.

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

4. **`CertPathValidatorException: Trust anchor for certification path not
   found`** à l'ouverture, alors que le même appel marche dans Postman :
   l'interception **HTTP Toolkit est restée active** sur le téléphone (VPN
   `tech.httptoolkit.android.v1` + proxy du PC). Le proxy re-signe le HTTPS avec
   son propre CA, que l'app Intratone patchée accepte (apk-mitm) mais pas notre
   app. Vérifier : `adb shell "ip -o link | grep tun0"` (une ligne = VPN actif)
   ou `adb shell dumpsys connectivity | Select-String httptoolkit`. Solution :
   arrêter l'interception (app HTTP Toolkit du téléphone → Stop).

5. **L'app n'apparaît pas dans la vraie voiture (ni dans « Personnaliser le
   lanceur »), alors qu'elle s'affiche dans le DHU** (26/12/2026, Seat Leon
   2017, USB, Android Auto 18.2). Les logs de la session voiture donnent :
   `W/CAR.VALIDATOR: Package DENIED; failed all other checks
   [com.avernet.portailauto]`. C'est le **validateur d'Android Auto côté
   téléphone** qui écarte l'app : le DHU (mode développeur) ne l'applique pas.
   - Ce n'est **pas** un défaut de manifeste : l'app déclare bien `template`
     (une app qui ne le déclare pas reçoit `Uses for TEMPLATE not defined`,
     message différent) ; elle échoue aux contrôles d'**origine**.
   - Ce n'est **pas** la voiture : le validateur tourne sur le téléphone. Les
     `package not found [de.vw.…, com.vw.…]` de la même session sont normaux
     (paquets VW absents du téléphone).
   - « Sources inconnues » (options développeur d'Android Auto) ne suffit pas
     pour une app Car App Library de catégorie **IOT** (retour de
     développeurs, forum openHAB, fév. 2026 ; non confirmé par la doc Google).
   - **Essayé sans effet** : réinstaller avec
     `adb install -r -i com.android.vending` (`installerPackageName` =
     `com.android.vending`, mais `initiatingPackageName` reste
     `com.android.shell`).
   - **RÉSOLU (26/12/2026)** : diffusion via **Google Play (test interne)**.
     Installée depuis le Play Store (`installerPackageName` et
     `initiatingPackageName` = `com.android.vending`), l'app **apparaît dans la
     voiture** (Seat Leon 2017, USB) et fonctionne. La déclaration du facteur de
     forme « Android Auto » dans la Play Console n'a **pas** été nécessaire pour
     ce test. Voir « Google Play » plus bas.
   - Pour refaire le diagnostic sans portable : `adb logcat -G 32M` +
     `adb shell setprop log.tag.CarApp DEBUG` avant de brancher la voiture ;
     sans redémarrer le téléphone, au retour `adb logcat -d -v time >
     captures\logs-voiture\car-session.log` puis chercher `CAR.VALIDATOR`
     et `Car connection state changed`.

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
- **Si le script reste sur « waiting for phone… »** : le serveur d'unité
  centrale n'est pas démarré sur le téléphone (étape 2 oubliée, ou arrêté). Test :
  `adb shell "netstat -ltn | grep 5277"` doit renvoyer une ligne `LISTEN`.
- **Logs** pour comprendre un échec : `adb logcat | Select-String
  "CarApp|gearhead|portailauto"`.

## Prérequis pour compiler

- **Android Studio** installé (SDK Android dans
  `%LOCALAPPDATA%\Android\Sdk`, platform 36 : `compileSdk` et `targetSdk` = 36,
  exigé par Google Play ; Gradle télécharge la plateforme manquante tout seul
  si les licences sont acceptées).
- JDK 17+ (Java 21 Temurin installé) ; AGP 8.7.3, Gradle 8.9 (wrapper).
- Aucun secret n'est nécessaire pour compiler (ils se saisissent dans l'app).
  `local.properties` n'a besoin que de `sdk.dir` et, pour un bundle signé, des
  4 clés `release.*`.

Compiler et installer en ligne de commande (PowerShell, depuis `android-auto/`) :

```powershell
.\gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

Au premier lancement, l'écran « Réglages » s'ouvre : saisir les 5 valeurs.

## Google Play (test interne) — nécessaire pour la vraie voiture

Pourquoi : voir « Pièges rencontrés » n°5 (`CAR.VALIDATOR … DENIED`).

**Clé d'upload** (déjà créée, hors dépôt, `*.jks` est ignoré par git) :

```powershell
keytool -genkeypair -v -keystore $env:USERPROFILE\.android\portail-auto-upload.jks `
  -storetype PKCS12 -alias portail-upload -keyalg RSA -keysize 2048 `
  -validity 10000 -dname "CN=Portail Auto Upload"
```

puis `release.storeFile`, `release.storePassword`, `release.keyAlias`,
`release.keyPassword` dans `android-auto/local.properties` (modèle :
`local.properties.example`). **Sauvegarder le `.jks` et les mots de passe**
(gestionnaire de mots de passe) ; si la clé est perdue, Google permet de la
réinitialiser (Play App Signing), mais c'est une démarche en plus.

**Bundle** : `.\gradlew.bat bundleRelease` →
`app\build\outputs\bundle\release\app-release.aab` (signé avec la clé
d'upload ; Google re-signe avec sa propre clé pour la diffusion).

**À chaque nouvelle version envoyée** : incrémenter `versionCode` dans
`app/build.gradle` (Google refuse deux fois le même). Actuellement : 3
(`versionName` 1.1).

**Niveau d'API cible** : la Play Console a exigé `targetSdk` 36 (message « Votre
appli cible actuellement le niveau d'API 35… »). Passé à 36 le 26/12/2026
(`compileSdk` 36 aussi) : le build fonctionne avec AGP 8.7.3 / Gradle 8.9, sans
autre changement. Google relève cette exigence chaque année : prévoir de monter
`targetSdk` à chaque nouveau niveau.

**Contraintes à connaître** :
- L'app installée depuis Google Play est signée par Google : elle ne peut pas
  coexister avec l'APK debug (autre signature, même `applicationId`).
  Désinstaller l'APK debug avant d'installer la version Play, puis ressaisir
  les Réglages.
- L'`ANDROID_ID` (donc `device_id` côté Intratone) dépend de la signature de
  *l'app Intratone*, pas de la nôtre : changer de signature pour notre app ne
  modifie pas le `device_id` à saisir.

## Icône de l'app

**Choix (27/12/2026)** : une télécommande ambrée avec ses ondes radio, sur fond
anthracite en dégradé et aura chaude. Pourquoi : le portail (battant,
coulissant, garage) se confondait avec une clôture ou un garage dès qu'on le
dessinait en petit ; la télécommande se reconnaît tout de suite et dit ce que
fait l'app (envoyer l'ordre d'ouverture à distance). Le dessin source est
`docs/logo/icone-app.svg` ; les autres pistes (dont le portail) n'ont pas été
conservées.

- **Icône adaptative** (minSdk 29) : `ic_launcher_background.xml` (dégradés),
  `ic_launcher_foreground.xml` (télécommande, boutons découpés en `evenOdd`,
  remontée de 3,5 pour rester dans la zone sûre de 66 dp),
  `ic_launcher_monochrome.xml` (icônes thématiques Android 13+).
  Les vecteurs Android n'ont pas de masque : les découpes sont des sous-chemins.
- **Pas de fiche de store** : l'app n'existe qu'en test interne, aucune fiche
  n'a été créée. La seule icône qui compte est celle embarquée dans le `.aab` ;
  elle change sur le téléphone dès que la nouvelle version est installée.
  `docs/logo/icone-play-store-512.png` (512×512, plein cadre) est gardé pour
  la future fiche, **inutilisé** tant qu'elle n'existe pas (la Play Console le
  demanderait dans la fiche principale). Il vient de `icone-app.svg` : pour le
  régénérer, Edge headless
  (`msedge --headless --screenshot=… --window-size=512,512`) sur une page HTML
  contenant le SVG en 512×512. Si le dessin change, mettre à jour ensemble le
  SVG, les vecteurs `ic_launcher_*.xml` et ce PNG.
- L'icône du bouton dans la voiture (`ic_state_*`) n'a pas changé.

## Maintenance : garder l'app en test sur Google Play

**Décision (26/12/2026)** : l'app reste sur une **piste de test** (jamais en
production). Pourquoi : en production elle serait visible de tous alors
qu'elle ne marche que pour son propriétaire (il faut ses valeurs Intratone) ; elle
exigerait une fiche complète, une politique de confidentialité et une revue
Android Auto ; et elle exposerait publiquement le risque déjà noté dans
`CLAUDE.md` (l'app imite l'app officielle auprès d'une API privée).

**Vérifié** : installée depuis la piste de test **interne** (c'est la seule
piste utilisée, pas de test fermé), l'app apparaît et fonctionne dans la
voiture (Seat Leon 2017, USB). Aucune fiche de store n'a été créée.

**Non vérifié** (à confirmer dans la Play Console, pas de source officielle
consultée) : aucune expiration automatique d'une version active sur une piste
de test n'est connue ; surveiller quand même l'état de la version dans la
console.

**À surveiller régulièrement** :
- **`targetSdk`** : Google relève chaque année le niveau exigé (la console
  affiche un avertissement, ex. « doit cibler au minimum le niveau d'API 36 »).
  Monter `compileSdk` / `targetSdk` dans `app/build.gradle`, incrémenter
  `versionCode`, `bundleRelease`, renvoyer le `.aab`. Le passage 35 → 36 n'a
  demandé aucun autre changement ; AGP 8.7.3 pourrait demander une mise à jour
  pour un niveau plus récent.
- **API Intratone** : si l'app Intratone officielle évolue (`appversion`,
  `app_token`, format des réponses), notre app échouera à l'exécution sans
  erreur de build. Diagnostic : tableau « Si ça ne marche plus » de
  `docs/03-endpoints.md` (recapture avec l'app patchée si besoin).
- **App Intratone patchée** : ne jamais installer celle du Play Store (invalide
  l'enregistrement de l'appareil, `API_AUTHFAILED`). Garder
  `captures/apk-patched/` : en cas de réinstallation, réutiliser ces fichiers et
  ne pas relancer `apk-mitm` (le `device_id` dépend de la signature).
- **Clé d'upload** : sauvegarder `%USERPROFILE%\.android\portail-auto-upload.jks`
  et ses mots de passe (dans `android-auto/local.properties`, qui n'est pas
  versionné) hors du PC. Perdue, elle se réinitialise via la Play Console
  (Play App Signing), mais c'est une démarche en plus.
- **Compte développeur** : l'accès à la Play Console conditionne les mises à
  jour ; un blocage du compte par Google (le risque d'imitation de l'API
  Intratone) toucherait aussi les autres apps du compte. Repli prévu : app
  « média » (voir `CLAUDE.md`).
- **Interception HTTP Toolkit** : arrêter le VPN HTTP Toolkit du téléphone
  après chaque capture, sinon notre app échoue avec « Trust anchor for
  certification path not found » (piège n°4).

## État

- [x] Compilation OK.
- [x] Installation sur le téléphone, ouverture du portail depuis l'écran
  téléphone : **fonctionne**.
- [x] Écran voiture (via le Desktop Head Unit) : **fonctionne**, le bouton
  s'affiche et ouvre le portail.
- [x] Test dans la vraie voiture (Seat Leon 2017, USB) : **fonctionne depuis
  la version installée via Google Play** (test interne, `versionCode` 2,
  `targetSdk` 36). Avant : échec, l'app sideloadée était écartée par
  `CAR.VALIDATOR` (« failed all other checks », voir « Pièges rencontrés »
  n°5), même avec mode développeur + « Sources inconnues » ; le DHU ne
  reproduit pas ce contrôle.
- [x] Secrets sortis du build (saisie dans l'app) ; bundle `.aab` signé généré,
  sans aucune donnée personnelle.
- [x] Diffusion sur Google Play (test interne), installation depuis le Play Store.
- ~~Remplacer l'app Intratone patchée par celle du Play Store~~ : **abandonné**
  (invalide l'enregistrement de l'appareil, voir `docs/03-endpoints.md`). On
  peut en revanche retirer le certificat CA de HTTP Toolkit du téléphone quand
  on n'intercepte plus.
