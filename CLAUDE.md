# CLAUDE.md — Portail Auto

Instructions et contexte pour Claude Code sur ce projet.

## But du projet

Reproduire la requête HTTP d'ouverture du portail de l'app **Intratone**
(Android) afin de l'envoyer depuis nos propres outils, puis exposer un bouton
d'ouverture dans une app **Android Auto**. Usage personnel, compte et matériel
appartenant à l'utilisateur.

Voir `README.md` pour la feuille de route et l'état d'avancement.

## Règles de travail

- **Secrets** : ne JAMAIS committer d'identifiants, de jetons, de capture brute
  contenant des tokens, ni d'APK Intratone. Les captures vont dans `captures/`
  (ignoré par git). Les exemples de doc doivent utiliser des valeurs factices
  (`REDACTED`, `token_xxx`).
- **Documentation** : tenir `README.md` à jour (section « État actuel ») et
  consigner chaque étape de reverse engineering dans `docs/`. Mettre à jour la
  doc à chaque avancée.
- **Langue** : documentation et échanges en français.
- **Environnement** : Windows 11, shell PowerShell (tool Bash dispo aussi). Le
  téléphone à intercepter est sous Android.

## Structure

- `README.md` — présentation, architecture, feuille de route.
- `docs/` — notes de reverse engineering, étape par étape.
  - `01-capture.md` — mise en place de l'interception HTTPS, flux
    auth/ouverture complet.
  - `02-android-auto.md` — app Android Auto : structure, config, build.
  - `03-endpoints.md` — les 2 endpoints Intratone et comment retrouver chaque
    valeur à saisir dans l'écran « Réglages » de l'app.
  - `logo/` — `icone-app.svg` : dessin source de l'icône (reporté à la main
    dans les vecteurs `ic_launcher_*.xml`) ; `icone-play-store-512.png` :
    export 512×512 gardé pour la future fiche de store (inutilisé tant
    qu'elle n'existe pas).
- `captures/` — captures brutes (ignoré par git, peut contenir des secrets).
- `android-auto/` — app Car App Library (Java). Secrets saisis dans l'app
  (écran « Réglages ») ; `local.properties` (ignoré par git) ne garde que
  `sdk.dir` et la signature release, voir `local.properties.example`.
  `scripts/start-dhu.ps1` lance le simulateur d'écran de voiture.

## Décisions techniques

- **Pas de backend.** L'app Android Auto appelle directement l'API Intratone
  (`sip.intratone.info`) au lieu de passer par un serveur intermédiaire.
  - Pourquoi : l'argument habituel « pas de secret dans l'app » ne s'applique
    pas — cette app n'est jamais publiée, installée par sideload sur un seul
    téléphone personnel. Un backend n'aurait apporté qu'une indirection sans
    bénéfice ici (changer l'API sans réinstaller l'app, ouvrir depuis d'autres
    clients) : non nécessaire pour un usage mono-utilisateur.
  - Conséquence : les secrets (`app_token`, `tel` = numéro personnel,
    `device_id`, `gatePhone` = numéro du portail, `access_id`)
    se **saisissent dans l'app** (écran « Réglages », `AppConfig` /
    `SettingsActivity`) et restent dans ses préférences privées. Ils ne sont
    **plus** dans `local.properties` ni dans `BuildConfig` : l'app est
    désormais envoyée à Google Play (voir ci-dessous), le bundle ne doit donc
    contenir aucune donnée personnelle (vérifié : 0 occurrence).
    `local.properties` ne garde que `sdk.dir` et les clés `release.*`
    (signature du bundle).
- **Distribution : Google Play, test interne** (compte développeur de
  l'utilisateur, aucune fiche de store créée) — **validé en voiture le
  26/12/2026**. Pour livrer une nouvelle
  version : incrémenter `versionCode`, `.\gradlew.bat bundleRelease`, envoyer
  l'`.aab` dans la Play Console ; garder `targetSdk` au niveau exigé par Google.
  Pourquoi : en vraie voiture, le validateur d'Android Auto
  (`CAR.VALIDATOR: Package DENIED; failed all other checks`) écarte une app
  Car App Library de catégorie IOT installée hors Play Store, même avec
  « Sources inconnues » ; le DHU, lui, ne le reproduit pas. Détails et
  tentative d'installateur `com.android.vending` sans effet : `docs/02-android-auto.md`.
  Repli prévu si Google Play pose problème : app « média » (plus permissif
  avec les sources inconnues), au prix d'une autre interface voiture.
  **Risque assumé** : l'app imite l'app officielle (`app_id`, `app_token`) vis-à-vis
  de l'API Intratone ; Google pourrait y voir une usurpation / API tierce non
  autorisée.
- **Ne jamais installer l'app Intratone du Play Store** : elle invalide
  l'enregistrement de l'appareil (`API_AUTHFAILED`). On garde la version
  patchée (`apk-mitm`), voir `docs/03-endpoints.md`.
- **Android Auto en Java**, pas Kotlin (préférence utilisateur), avec Gradle
  en Groovy DSL (`build.gradle`, pas `.kts`) pour rester cohérent.
- **Catégorie Car App Library : IOT** (`androidx.car.app.category.IOT`) —
  catégorie dédiée au contrôle d'équipements connectés (portails, portes),
  introduite pour ce cas d'usage précis.
- **Écran voiture en `MessageTemplate`** (préféré à `GridTemplate` et
  `PaneTemplate`, comparés dans le DHU). La doc IOT recommande plutôt
  `GridTemplate` : si une vraie unité centrale refuse le `MessageTemplate`
  (écran d'erreur générique), revenir à la grille (commit `8100971`).
- **Car App Library 1.8.0**, avec `androidx.car.app.minCarApiLevel` = 6 déclaré
  dans `<application>` (PAS dans `<service>`, sinon `getAppInfo onFailure` et
  écran d'erreur générique côté voiture) et `<uses name="template" />` dans
  `automotive_app_desc.xml`. Voir `docs/02-android-auto.md` → Pièges rencontrés.
- **Pas d'OkHttp/Retrofit/Gson** : les deux appels HTTP sont assez simples
  pour `java.net.HttpURLConnection` + `org.json` (déjà dans le SDK Android),
  évite une dépendance de plus pour un besoin minime.

## Attribution git

- Commits : `Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>`
- PR : `🤖 Generated with [Claude Code](https://claude.com/claude-code)`
