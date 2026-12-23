# ICD-10 PKM Teku

Android app scaffold for searching an offline ICD-10 database, with PKM shortcuts
and favorites.

## Database

The app reads `app/src/main/assets/icd10.db` when that asset exists. Generate it
from an ICD-10 CSV or JSON source file with:

```sh
python3 build_icd10_db.py path/to/icd10.csv \
  --output app/src/main/assets/icd10.db
```

The input data is not included. The generator accepts fields such as `code`,
`description`, `desc_en`, and `desc_id`, and creates the `icd10_master`,
`icd10_fts`, `pkm_shortcuts`, and `favorites` tables. Without a generated
database, the app opens with an empty catalog and displays setup guidance.

## Build

```sh
./gradlew assembleDebug
```

The debug APK is written to
`app/build/outputs/apk/debug/app-debug.apk`. The **Build ICD10 APK** GitHub
Actions workflow can also be started manually; it uploads the APK as the
`icd10-pkm-apk` artifact.
