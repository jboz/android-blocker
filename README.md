# Android Blocker

Application Android (sans root) qui coupe l'accès Internet (Wi‑Fi **et** données mobiles) des applications que tu choisis.

## Aperçu

<img src="app/src/main/res/drawable-nodpi/ic_launcher_art.png" alt="Icône d’Android Blocker : des ciseaux coupent un signal Wi-Fi" width="96">

Cette icône apparaît dans l’en-tête de l’application et dans le lanceur Android.

| Mode clair | Mode sombre |
| :---: | :---: |
| <img src="docs/screenshots/android-blocker-clair.png" alt="Android Blocker en mode clair, blocage désactivé et liste des applications" width="280"> | <img src="docs/screenshots/android-blocker-sombre.png" alt="Android Blocker en mode sombre, blocage actif et applications sélectionnées" width="280"> |

## Utilisation
1. Ouvre **Android Blocker**, recherche une appli et active son interrupteur (les applis cochées remontent en haut de la liste).
2. Appuie sur **Activer le blocage** et accepte la demande de connexion VPN d'Android (une seule fois).
3. Les applis sélectionnées n'ont plus Internet ; les autres ne sont pas affectées.
   Tu peux cocher/décocher pendant que le blocage est actif : c'est appliqué immédiatement.
4. **Désactiver le blocage** ou **Tout décocher** rétablit l'accès.

Filtres : « Sélection uniquement » et « Applis système ».

La flèche à côté de l’interrupteur ouvre l’application directement, sans modifier
sa sélection ni désactiver son blocage. Elle n’apparaît que pour les applications
qui peuvent être lancées.

### Mises à jour

À l’ouverture, Android Blocker consulte la dernière version stable sur GitHub au plus
une fois toutes les 24 h. Le menu **Plus d’options › Vérifier les mises à jour** permet
de relancer la vérification sans attendre. Si une version plus récente est disponible,
**Télécharger l’APK** ouvre le lien direct du fichier dans le navigateur. L’appli ne
télécharge et n’installe rien automatiquement. Sans connexion, le blocage continue de
fonctionner.

## Fonctionnement
L'appli crée un **VPN local** (`VpnService`) qui n'englobe *que* les applis sélectionnées
(`addAllowedApplication`). Tout leur trafic (IPv4, IPv6, DNS) est lu puis jeté sur le téléphone :
le VPN ne le transmet à aucun serveur.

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
Android installe le package `com.banan4.androidblocker` comme une nouvelle
application : les sélections et l’autorisation VPN de l’ancienne installation
ne sont pas transférées.

Prérequis : Android SDK (plateforme 36) et JDK 17 ou 25 pour exécuter le wrapper Gradle 9.3.1.
Dans Android Studio, sélectionne ce JDK dans **Paramètres › Build, Execution, Deployment › Build Tools › Gradle › Gradle JDK**.
En ligne de commande, utilise `JAVA_HOME`. Le code reste compilé pour Java 17 et l’appli prend toujours en charge Android 7.0 (API 24) minimum.

## Release automatique (GitHub Actions)
Chaque push/merge sur `main` lance [.github/workflows/release.yml](.github/workflows/release.yml) :
il compile l'APK signé et publie une release GitHub `v1.0.<n>` (`n` = numéro d'exécution, utilisé aussi comme `versionCode`).
Les notes de release listent automatiquement les messages de commit depuis la release précédente : soignez donc vos messages de commit.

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
