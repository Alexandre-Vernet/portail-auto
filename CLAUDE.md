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
  - `01-capture.md` — mise en place de l'interception HTTPS.
- `captures/` — captures brutes (ignoré par git, peut contenir des secrets).
- `backend/` — (à venir) serveur `POST /open`.
- `android-auto/` — (à venir) app Car App Library.

## Décisions techniques

- (à compléter au fil de l'eau)

## Attribution git

- Commits : `Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>`
- PR : `🤖 Generated with [Claude Code](https://claude.com/claude-code)`
