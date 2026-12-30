# Mon Budget

Application Android (Kotlin, Jetpack Compose) de gestion de budget personnel. Android 8.0 ou plus récent.
Aucune permission, aucun accès à Internet : les données sont dans un fichier JSON du stockage privé.

- `Logic.kt` : calculs (solde, prévision, échéances, budgets), sans dépendance à Android.
- `Store.kt`, `BudgetViewModel.kt` : enregistrement, sauvegarde, export.
- `ui/` : les écrans.

## Construire

Créer `local.properties` avec `sdk.dir=/chemin/vers/le/sdk`, puis :

    ./gradlew testDebugUnitTest assembleRelease

L'APK est dans `app/build/outputs/apk/release/`.

## Mises à jour automatiques

À chaque envoi sur `main`, `.github/workflows/apk.yml` lance les tests, construit l'APK signé et le publie dans les
Releases. Si un test échoue, rien n'est publié. Il faut deux secrets dans Settings > Secrets and variables > Actions :

- `KEYSTORE_BASE64` : le contenu de `keystore/mon-budget.jks` en base64
- `KEYSTORE_PASSWORD` : la valeur `password` de `keystore/keystore.properties`

## Clé de signature

`keystore/` contient la clé et son mot de passe. Le dossier est ignoré par git et ne doit jamais être publié. Android
n'accepte une mise à jour que si elle est signée avec la même clé : à conserver.
