# Mon Budget

Application Android (Kotlin, Jetpack Compose) de gestion de budget personnel. Android 8.0 ou plus récent.
Aucune permission, aucun accès à Internet : les données sont dans un fichier JSON du stockage privé.

- `Logic.kt` : calculs (solde, prévision, échéances, budgets), sans dépendance à Android.
- `Store.kt`, `BudgetViewModel.kt` : enregistrement, sauvegarde, export.
- `ui/` : les écrans.

## Télécharger

[MonBudget.apk](https://github.com/zenkoe/Applis-buget/raw/main/telechargement/MonBudget.apk) (version 1.1), à installer par-dessus la version précédente.

## Version web (iPhone, ordinateur)

Dans `docs/` : une application web installable, sans dépendance, qui fonctionne hors ligne. Mêmes calculs et même format
de sauvegarde que l'application Android. Les données restent dans le navigateur de l'appareil.

- Mise en ligne : Settings > Pages > Deploy from a branch > `main`, dossier `/docs`.
- Après chaque modification de `docs/` : `node web/version.mjs`, sinon les appareils gardent l'ancienne version.
- Tests : `node --test web/logic.test.mjs`

## Construire

Créer `local.properties` avec `sdk.dir=/chemin/vers/le/sdk`, puis :

    ./gradlew testDebugUnitTest assembleRelease

L'APK est dans `app/build/outputs/apk/release/`.

## GitHub Actions

À chaque envoi sur `main`, `.github/workflows/apk.yml` lance les tests. L'APK est construit et signé à la main :

    BUILD_NUMBER=2 ./gradlew assembleRelease

`BUILD_NUMBER` doit augmenter à chaque version (la 1.1 utilisait 1).

Facultatif : avec ces deux secrets dans Settings > Secrets and variables > Actions, l'APK est aussi publié
automatiquement dans les Releases.

- `KEYSTORE_BASE64` : le contenu de `keystore/mon-budget.jks` en base64
- `KEYSTORE_PASSWORD` : la valeur `password` de `keystore/keystore.properties`

## Clé de signature

`keystore/` contient la clé et son mot de passe. Le dossier est ignoré par git et ne doit jamais être publié. Android
n'accepte une mise à jour que si elle est signée avec la même clé : à conserver.
