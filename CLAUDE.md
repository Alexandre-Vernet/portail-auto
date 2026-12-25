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
    valeur de `local.properties`.
- `captures/` — captures brutes (ignoré par git, peut contenir des secrets).
- `android-auto/` — app Car App Library (Java). Secrets dans
  `local.properties` (ignoré par git) ; voir `local.properties.example`.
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
    vivent dans `android-auto/local.properties` (jamais committé), injectés
    au build via `BuildConfig`.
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
