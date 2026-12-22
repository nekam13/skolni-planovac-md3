# AGENTS.md

## Projekt

Nativní Android aplikace Školníček (`cz.skolnicek.app`). Kotlin, Jetpack Compose, Material 3, Room, DataStore, WorkManager. Původní webový prototyp je v `legacy-web/` a slouží jen jako reference chování a formátu dat.

## Build a testy

```sh
export ANDROID_HOME=$HOME/android-sdk
$HOME/gradle-9.9.4/bin/gradle :app:testDebugUnitTest :app:assembleRelease --no-daemon
```

Wrapper `./gradlew` používá Gradle 9.9.4. V tomto prostředí je spolehlivější lokální Gradle 9.9.4 a Android SDK 37.1. SDK je v `local.properties`.

## Klíčové invarianty

- Výchozí rozvrh se nikdy nepřepisuje suplováním. Suplování je `DayException` vázaná na datum.
- Dvojhodinovka se spojuje jen při stejné trojici předmět + učitel + místnost a navazujících slotech.
- Známka `x-` má hodnotu `x + 0.5`; hvězdička `*` do průměru nevstupuje; váha je 1–10.
- Písemka i domácí úkol se po uložení navážou na zvolenou hodinu předmětu v daný den; pokud zvolená hodina zanikne, použije se první dostupná hodina předmětu. Po vložení známky dostane písemka `gradeId` a zmizí z aktivních.
- Barva předmětu je hash názvu, ne náhodná.
- Jazyk rozhraní drží `LanguagePreference` (synchronní prefs) a `AppLocale` (formátování data, času a čísel). Přepnutí jazyka zapíše prefs dřív než `recreate()`, takže nová aktivita startuje ve zvoleném jazyce a `rememberSaveable` podstránka Nastavení zůstane otevřená.
- Množné číslo jde přes `plurals` (`unit_*`) a `Plurals`/`pluralX`; v UI nezůstávají napevno zapsané české věty. České texty jsou v `tools/strings_cs.json`, anglické v `tools/translations_en.json`, `tools/generate_strings_xml.py` z nich generuje `<string>` i `<plurals>`.
- Vzorová data jsou označená v tabulce `demo_markers`. `clearDemoData()` smaže jen označené položky a ponechá uživatelská data. Zvonění se do markerů počítá, ale `demoPresent` se podle něj nevyhodnocuje.
- Repository je jediný zdroj pravdy; každá změna zvyšuje `revision` a nastavuje `updatedAt`. `persist()` přepisuje jen tabulky, jejichž data se změnila.
- Známky, písemky a domácí úkoly nesou `periodId` (`2025/2026-1`). Obrazovky a průměry používají `currentGrades` / `currentExams` / `currentHomework`; starší pololetí zůstávají v `grades` / `exams` / `homework` jako archiv.
- `SchoolPeriods.normalize()` doplní školní rok, pololetí a datum přelomu. Databáze je verze 8 s migracemi 1→2 (`periodId`, školní rok), 2→3 (`homework`), 3→4 (`attendance`, `report_grades`, poznámka ke známce, nastavení docházky), 4→5 (`activities`, kraj v `app_meta`, zdroj volna), 5→6 (`springTurnus`), 6→7 (`country`) a 7→8 (`school_actions`); staré záznamy bez `periodId` nebo `schoolYear` se při načtení přiřadí aktuálnímu období.
- Školní akce (`SchoolAction`) se vážou na datum nebo rozsah hodin, označují hodiny v `ScheduleEngine.lessonsForDate` jako `excused`, ale nikdy nemění výchozí rozvrh. Jejich hodiny zůstávají ve jmenovateli procenta absence, nezapočítávají se však jako zameškané.
- Mimoškolní aktivity jsou jen v `activities` a `ScheduleEngine.activitiesForDate`; nikdy nevstupují do `lessonsForDate`, `AttendanceEngine` ani do odučených hodin.
- `AttendanceStatus.PRESENT` je potvrzená přítomnost. `markDayPresent()` doplní PRESENT jen do hodin, které už skončily a nemají žádný záznam; existující ABSENT/LATE/EARLY nepřepisuje.
- `CzechCalendar` je offline zdroj svátků a prázdnin. `applyCzechCalendar(region)` nahradí jen záznamy se `source == CzechCalendar.SOURCE`; ruční volno (`source == ""`) zůstává. Jarní prázdniny se řídí turnusem kraje a rotačním pořadím podle roku.
- Docházka se počítá z `ScheduleEngine.lessonsForDate`, takže respektuje volno, suplování, praktika i odpadlé hodiny. Plánovaná absence v budoucnosti se do procenta nezapočítá, ale zobrazí se jako `planned`. Budoucí rychlé označení v rozvrhu se ukládá jako plánovaná absence.
- Nový školní rok archivuje známky a písemky. Předměty, na které archiv odkazuje, zůstávají i při volbě „nepřenášet předměty“.
- Synchronizace zapisuje JSON přes SAF, řeší konflikty podle `updatedAt` a používá debounce + mutex.
- Týdenní PDF se skládá z `ScheduleEngine.scheduleForDate` a `groupLessons`, takže respektuje volno, suplování, H0 i dvojhodinovky. Ukládá se přes SAF nebo se sdílí přes `FileProvider` z `cacheDir/exports`.
- Notifikace se plánují přes WorkManager; plánovač nesmí shodit aplikaci, když WorkManager není inicializovaný.
- Widgety jsou Glance (`CompactWidget`, `DayWidget`) a čtou data přes `WidgetContentBuilder` z repository. Obnovují se při uložení, v 15minutovém intervalu a na hranicích hodin; mimoškolní aktivity se do počtu školních hodin nezapočítávají. O víkendu, o svátku a při prázdném rozvrhu musí vždy zobrazit konkrétní stav (`Víkend` / `Bez výuky` + nejbližší školní den), nikdy nesmí zůstat na loading layoutu; `compactSafe` / `daySafe` vrací fallback i při chybě dat.
- `DailyQuotes` vybírá stabilní citát dne: 10 na každý den v týdnu, 20 na prázdniny a 5 na státní svátky 28. 10. a 17. 11.
- Nastavení je rozdělené na přehled a podstránky; `springTurnus` (0 = výchozí podle kraje, 1–6 = ruční volba) se ukládá v `AppSettings`.
- iOS `SettingsView` je přehled s rychlými přepínači a podstránkami (`UI/Settings/*`): vzhled, synchronizace a záloha, výchozí rozvrh, prázdniny, docházka, oznámení, školní rok. `SyncManager` (bookmark + JSON + debounce) a `ReminderScheduler` (`UserNotifications`) drží stejné chování jako Android.
- `AppSettings.country` (prázdné = `CZ`) určuje zemi svátků; `HolidayCatalog` v `data/model/Holidays.kt` drží providery pro CZ, SK, PL, DE, AT, US, UK. Pro Česko musí vracet přesně stejná data jako `CzechCalendar` (regresní test `HolidayProvidersTest`). Neznámá země padá na Česko.
- `Language` (`SYSTEM`/`CS`/`EN`) je v `UserPrefs` a `LocalizedContent` v `MainActivity` přebíjí locale celého Compose stromu; změna jazyka nesmí vyžadovat restart ani ztrátu dat.
- Texty v UI výhradně přes `stringResource(R.string.*)`; zdroj pravdy je `tools/strings_cs.json` + `tools/translations_en.json` a `python3 tools/generate_strings_xml.py`. Chybějící překlad padá na češtinu. Literální `%` v textu musí být `%%`, jinak `String.format` spadne.

## UI konvence

- Žádné emoji. Pouze `Icons.Rounded.*` / `Icons.Outlined.*`.
- Material 3 Expressive komponenty (`MaterialExpressiveTheme`, `MotionScheme.expressive()`), české texty, číselné formátování s českou čárkou.
- Tonální plochy (`surfaceContainer*`), žádné `OutlinedCard`/`BorderStroke`; primární akce jako `FilledTonalButton` nebo ExtendedFAB.
- Přístupnost: každé ikonové tlačítko má `contentDescription`.
- Obrazovky: `Rozvrh`, `Písemky`, `Předměty`, `Nastavení` ve `NavigationBar`; na širokých displejích `NavigationRail`. Detail předmětu je součást obrazovky Předměty (na tabletu dvousloupcově).
- `ExpandableFabMenu` je na Rozvrhu (hodina + aktivita), Předmětech (známka + absence) a Písemkách. Na Předmětech je `Přidat předmět` až pod seznamem, ne ve FAB.
- Předměty mají `HorizontalPager` s kartou Vývoj známek a Přehled absence (jen při zapnuté docházce) a viditelnými tečkami. Aktuální hodina v rozvrhu má tonální okraj a popisek „Právě probíhá“; docházku lze zadat až po jejím konci.
- Onboarding má tři kroky: Vzhled → Zvonění/rozvrh/oblast → Sledování absence. Musí jít znovu spustit z Nastavení.
- Expresivní vrstva: `PageHeader` má gradientní hero s dekorativními `MaterialShapes`, `expressiveShape(seed)` vybírá stabilní tvar pro předměty, kalendář, statistiky a ikony. Neměň náhodně tvary ani barvy mimo hash předmětu.
- Screenshoty se generují testem `ScreenshotTest` do `app/build/screenshots` a kopírují na stejné cesty `assets/screenshots/`; obrazovka Předměty je `03-predmety.png`, onboarding `05-uvitani.png`.

## Testy

`app/src/test` obsahuje 200 JVM testů, Robolectric repository testy a Compose smoke testy (včetně `MainActivity`). Při změně modelu nebo repository spusť celou sadu. `ScreenshotTest` generuje reálné screenshoty do `app/build/screenshots`; po změně UI je zkopíruj do `assets/screenshots/`.

## Apple platformy

- `ios/` je nativní SwiftUI aplikace pro iPhone a iPad (iOS/iPadOS 17+), zdroj projektu `ios/project.yml` pro XcodeGen, modelové testy `swift test` (běží i na Linuxu).
- Model musí zůstat kompatibilní s Androidem: stejné JSON zálohy, stejné výpočty rozvrhu, docházky i známek, stejné `periodId` a stejné chování svátků.
- Texty v `ios/Skolnicek/Localization/` (`CsStrings`, `EnStrings`), chybějící klíč se bere z češtiny. Postup sestavení a podepsání je v `docs/IOS.md`.

## Release a Orion Store

- Veřejný release APK sestavuje a podepisuje CI workflow `.github/workflows/release.yml`; lokálně se release APK nepodepisuje.
- Workflow se spouští pushnutím tagu `v*` nebo ručně přes `workflow_dispatch`. Nainstaluje JDK 21, Android `platforms;android-37.1` a `build-tools;36.0.0`, spustí `:app:lintDebug`, `:app:testDebugUnitTest` a `:app:assembleRelease`.
- Repository secrets pro podpis: `SIGNING_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
- Workflow dekóduje keystore do dočasného `skolnicek-release.keystore`, vytvoří dočasný `keystore.properties`, ověří, že tag/input odpovídá `versionName` a že výsledné APK není podepsané debug certifikátem. APK přejmenuje na `skolnicek-<verze>.apk` a přiloží ho k GitHub Release. Keystore, properties i pomocný release body vždy smaže přes `if: always()`.
- Před vydáním zvyš `versionCode` a `versionName` v `app/build.gradle.kts`, aktualizuj `RELEASE_NOTES_<verze>.md`, screenshoty a metadata. Workflow odmítne tag, jehož verze neodpovídá `versionName`.
- Workflow staví i Apple verzi: `build-ios` na `macos-15` spustí `swift test`, vygeneruje projekt přes XcodeGen a sestaví nepodepsanou IPA `dist/skolnicek-<verze>-ios.ipa`, kterou job `publish` přiloží ke stejnému GitHub Release jako APK.
- Vydání se provádí pushnutím tagu, např. `git tag -a v1.0.8 -m "Školníček 1.0.8" && git push origin v1.0.8`.
- `.gitignore` musí vždy obsahovat `*.keystore`, `*.jks` a `keystore.properties`; žádný klíč ani properties se nesmí commitnout.
- Lokální build bez `keystore.properties` používá debug podpis jen pro vývoj a testování, nikdy pro publikaci.
- Release tag má tvar `v<verze>` a asset `skolnicek-<verze>.apk` (musí obsahovat `skolnicek` kvůli `releaseKeyword`).
- Katalogový záznam je `orion-store.json`, postup a ověření v `docs/ORION_STORE.md`.
- Ikona `assets/icon-512.png`, screenshoty `assets/screenshots/`, promo `assets/feature-graphic.png`.
