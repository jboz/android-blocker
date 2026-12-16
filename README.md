# Android Blocker

Application Android (sans root) qui coupe l'accès Internet (Wi‑Fi **et** données mobiles) des applications que tu choisis.

## Utilisation
1. Ouvre **Android Blocker**, recherche une appli et active son interrupteur (les applis cochées remontent en haut de la liste).
2. Appuie sur **Activer le blocage** et accepte la demande de connexion VPN d'Android (une seule fois).
3. Les applis sélectionnées n'ont plus Internet ; les autres ne sont pas affectées.
   Tu peux cocher/décocher pendant que le blocage est actif : c'est appliqué immédiatement.
4. **Désactiver le blocage** ou **Tout décocher** rétablit l'accès.

Filtres : « Sélection uniquement » et « Applis système ».

## Fonctionnement
L'appli crée un **VPN local** (`VpnService`) qui n'englobe *que* les applis sélectionnées
(`addAllowedApplication`). Tout leur trafic (IPv4, IPv6, DNS) est lu puis jeté : rien ne sort du téléphone,
aucun serveur externe n'est utilisé.

Limites :
- Android n'autorise qu'un seul VPN à la fois (incompatible avec un autre VPN actif).
- Pour un blocage qui résiste à tout, active dans *Paramètres › Réseau › VPN › Android Blocker* l'option
  **VPN permanent** (« Always-on ») : c'est la méthode recommandée pour restaurer le blocage après redémarrage.
  Android Blocker tente aussi de le relancer au démarrage, mais Android peut refuser le démarrage d'un service en arrière-plan.

## Compiler / installer
```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
Prérequis : JDK 17+, Android SDK (plateforme 36). Android 7.0 (API 24) minimum.

## Release automatique (GitHub Actions)
Chaque push/merge sur `main` lance [.github/workflows/release.yml](.github/workflows/release.yml) :
il compile l'APK signé et publie une release GitHub `v1.0.<n>` (`n` = numéro d'exécution, utilisé aussi comme `versionCode`).

À faire une seule fois : créer une clé de signature **et la garder précieusement** (sans elle, plus de mise à jour possible) :
```bash
keytool -genkeypair -keystore coupenet-release.jks -alias coupenet \
  -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Android Blocker"
```
Puis ajouter les secrets du dépôt (*Settings › Secrets and variables › Actions*), par exemple avec `gh` :
```bash
base64 -w0 coupenet-release.jks | gh secret set SIGNING_KEYSTORE_BASE64
gh secret set SIGNING_STORE_PASSWORD   # mot de passe du keystore
gh secret set SIGNING_KEY_PASSWORD     # mot de passe de la clé (souvent le même)
gh secret set SIGNING_KEY_ALIAS --body coupenet
```
En local, sans ces variables, `assembleRelease` signe avec la clé debug.
