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

- (vide pour l'instant)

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
