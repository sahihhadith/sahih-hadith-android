# Third-party licences

| Asset | Files | Licence | Source |
| --- | --- | --- | --- |
| Amiri (matn typeface) | `app/src/main/res/font/amiri_regular.ttf`, `amiri_bold.ttf` | SIL Open Font License 1.1 — see `OFL-Amiri.txt` | https://github.com/aliftype/amiri |
| IBM Plex Sans Arabic (UI typeface) | `app/src/main/res/font/plex_*.ttf` | SIL Open Font License 1.1 — see `OFL-IBM-Plex-Sans-Arabic.txt` | https://github.com/IBM/plex |
| Material icons (toolbar, tab bar, card actions) | `app/src/main/res/drawable/ic_*.xml` | Apache License 2.0 | https://fonts.google.com/icons |
| Application icon | `app/src/main/res/mipmap-*/ic_launcher.png` | Project asset, copyright the project owner | supplied by the project owner |

Both fonts are redistributed unmodified as embedded resources. The OFL permits bundling them in an
application and requires that this licence notice travel with them, which it does here.
The Material icon paths are used under Apache 2.0, which is compatible with GPL-3.0.

The hadith data is **not** part of this repository — see `../data/README.md`.

## Sample data

`app/src/test/resources/api-page-0001.json` is a single 100-hadith page, included only as a test
fixture for the API parser (`ApiTest.kt`). It is content from the «صحيح الحديث» dataset and stays
under that dataset's own licence (personal, non-commercial use, attribution required — see the
dataset repository), not under the GPL that covers this program's code.
