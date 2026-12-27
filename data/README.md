# Hadith data

The app ships **no hadith text**. On first run it downloads the dataset from the published API and
stores it in a local SQLite database, so it works offline afterwards.

API base: `https://cdn.jsdelivr.net/gh/sahihhadith/sahih-hadith-api@main/api/v1`

- `manifest.json` — dataset version, entry count, page count and a sha256 checksum
- `pages/0001.json` … `pages/0084.json` — 100 hadiths per page
- `catalog.json`, `index.json`, `hadith/{id}.json` — supporting endpoints

The client verifies the checksum before replacing anything: it re-serialises every downloaded hadith
object into the exact compact JSON form the manifest describes and compares the sha256. A mismatch,
a missing page or a version mismatch leaves the existing data untouched.

## Licence

The dataset is a separate work from this application and is **not** covered by the GPL-3.0 licence in
`../LICENSE`. It is distributed under the project owner's own data licence (currently
non-commercial), which is why it is not bundled in this repository and not shipped inside the APK
built from it.

Anyone building this app needs to obtain the data under that licence, or point
`ApiUpdater.BASE` at their own copy.

## Offline behaviour

- Fresh install with network: data arrives on first run, then everything works offline.
- Fresh install without network: the app opens with an empty list and fetches as soon as it can.
- Existing install: the bundled/previous data keeps working; a failed check changes nothing.
