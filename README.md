# Portail Auto

Ouvrir à distance un portail piloté par **Intratone**, d'abord depuis un script,
puis à terme depuis une application **Android Auto** (un gros bouton sur l'écran
de la voiture).

## Contexte

- Le portail est actuellement ouvert via l'application mobile **Intratone**
  (interphone/contrôle d'accès GSM de Cogelis).
- Objectif final : reproduire la requête réseau déclenchée par l'app Intratone
  pour pouvoir l'envoyer depuis nos propres outils (backend + app Android Auto).
- Usage strictement personnel : notre propre compte, notre propre portail,
  nos propres appareils.

## Architecture visée

```
App Android Auto  →  backend "portail"  →  API Intratone
   (bouton)           (login + refresh token)
```

Le backend détient les identifiants, gère le rafraîchissement du jeton et expose
une seule route `POST /open`. L'app Android Auto reste triviale et ne contient
aucun secret.

## Feuille de route

1. **[EN COURS] Capture de la requête** — intercepter et visualiser l'appel HTTP
   que fait l'app Intratone Android lors de l'ouverture du portail.
2. Analyse : URL, méthode, en-têtes, jeton d'auth, corps, flux de login/refresh.
3. Replay manuel (curl / HTTP Toolkit) pour valider qu'on peut ouvrir sans l'app.
4. Backend minimal `POST /open`.
5. App Android Auto (Car App Library, catégorie IOT) appelant le backend.

## État actuel

- **Étape 1 (capture) en cours.** Chemin retenu : téléphone **non rooté** +
  **HTTP Toolkit** + **USB/ADB**. Plan B si pinning : repatch APK via `apk-mitm`.
  Voir `docs/01-capture.md`.

## Avertissements

- L'automatisation n'est pas prévue par les CGU Intratone ; sans garantie de
  stabilité (l'API peut changer).
- Obstacles techniques attendus : **certificate pinning** et **jetons expirants**.
- Ne jamais committer de secrets (identifiants, tokens, APK). Voir `.gitignore`.
