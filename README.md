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
- Flux complet identifié et **validé en rejouant les requêtes hors app** :
  1. `POST https://sip.intratone.info/api/auth/device` (form-urlencoded :
     `app_id`, `app_token`, `tel`, `device_id`, `appversion`) → renvoie un JWT
     frais (+ `expire_at`).
  2. `POST https://sip.intratone.info/api/access/open/clemobil`
     (form-urlencoded : `phonenumber` = numéro du portail, ≠ `tel` ci-dessus
     qui est votre numéro personnel ; `access_id`) avec ce JWT en
     `Authorization: Bearer` → ouvre le portail.
  - Détails, anonymisés, dans `docs/01-capture.md`.
- **App Android Auto fonctionnelle** dans `android-auto/` : projet Gradle/Java,
  Car App Library 1.8.0 (catégorie IOT, un bouton plein écran sur la voiture)
  + écran téléphone minimal. Les secrets sont dans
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
