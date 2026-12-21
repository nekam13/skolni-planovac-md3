# Přispívání do Školníčku

Díky, že chceš pomoct. Repozitář obsahuje dvě nativní aplikace nad stejným
datovým formátem: Android (`app/`, Kotlin + Jetpack Compose) a Apple
(`ios/`, Swift + SwiftUI).

## Rychlý start

```sh
export ANDROID_HOME=$HOME/android-sdk
./gradlew :app:testDebugUnitTest      # Android testy
./gradlew :app:assembleDebug          # debug APK

cd ios && swift test                  # modelové testy Apple verze (i na Linuxu)
```

Podrobnosti k Apple verzi jsou v [`docs/IOS.md`](IOS.md).

## Přidání nového jazyka

### Android

1. Texty se berou výhradně z `app/src/main/res/values/strings_ui.xml`
   (čeština, výchozí a záložní jazyk). Nikdy nepiš český text přímo do
   Composable – použij `stringResource(R.string.klíč)`.
2. Zdroj pravdy je `tools/strings_cs.json` a `tools/translations_en.json`.
   Po úpravě spusť:

   ```sh
   python3 tools/generate_strings_xml.py
   ```

3. Nový jazyk: přidej hodnotu do `cz.skolnicek.app.data.model.Language`
   (kód jazyka) a vytvoř `app/src/main/res/values-<kód>/strings_ui.xml`.
   Klíč, který v překladu chybí, se automaticky bere z češtiny.
4. Jazyk se v aplikaci přepíná přes `LocalizedContent` v `MainActivity`, takže
   se změna projeví bez restartu a bez ztráty dat.

### Apple

1. Doplň překlady do `ios/Skolnicek/Localization/<Kod>Strings.swift`.
2. Přidej jazyk do `Language` v `ios/Skolnicek/Model/Models.swift` a do
   `L10n`.
3. Chybějící klíč se bere z češtiny, aplikace nikdy nezobrazí prázdný text.

## Přidání nové země pro svátky a prázdniny

1. Implementuj `HolidayProvider`:
   - Android: `app/src/main/java/cz/skolnicek/app/data/model/Holidays.kt`
   - Apple: `ios/Skolnicek/Model/Holidays/<Zeme>Holidays.swift`
2. Zemi a její regiony přidej do `HolidayCatalog.countries` (kód země, název,
   časové pásmo, regiony).
3. Napiš test pro aktuální a následující školní rok. U Česka navíc platí, že
   `HolidayCatalog` musí vracet přesně stejná data jako `CzechCalendar`
   (regresní test `HolidayProvidersTest`).
4. Do komentáře třídy napiš zdroj dat (ministerstvo školství, zákon).
   Pokud termíny školního volna nejsou dostupné, vrať jen státní svátky a
   doplň `TODO` s chybějícím zdrojem. Data se nevymýšlejí.
5. Pohyblivé svátky (Velikonoce, díkůvzdání, bank holidays) se počítají
   algoritmicky, nikdy natvrdo pro konkrétní rok.

## Pravidla pro Pull Request

- Jeden PR = jeden účel. Uveď, které akceptační kritérium issue splňuje.
- Neměň veřejné API ani datový formát bez zdůvodnění v popisu PR.
- Nepřidávej závislosti bez zdůvodnění.
- UI: žádné emoji, jen `Icons.Rounded.*` / `Icons.Outlined.*`, české texty bez
  diakritických zkratek, tonální plochy, `contentDescription` u každé ikony.
- Před odesláním spusť `:app:lintDebug`, `:app:testDebugUnitTest` a u Apple
  změn `swift test`.
- Necommituj `*.keystore`, `*.jks`, `keystore.properties` ani build artefakty.
