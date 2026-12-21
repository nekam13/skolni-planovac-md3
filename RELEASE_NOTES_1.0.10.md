# Školníček 1.0.10

Toto vydání dokončuje lokalizaci z issue #11: v UI, widgetech ani v oznámeních
už nezůstávají napevno zapsané české věty. Všechno je v jazyce rozhraní a
čeština zůstává fallback.

Vydané soubory: `skolnicek-1.0.10.apk` pro Android a `skolnicek-1.0.10-ios.ipa`
pro iPhone a iPad. Balíček zůstává `cz.skolnicek.app`.

## Co je nově přeložené

- **Widgety**: `Právě probíhá`, `Následující hodina`, `Další školní den`,
  `Volno`, `Prázdniny`, `Zatím není naplánovaná další výuka.`, `Písemka: …`,
  `DÚ: …`, `První: …`, `Otevřít Školníček`, `Kroužky a aktivity`, `Změna`,
  `Dnes žádné vyučování.` a `Bez výuky` jdou z resources. Počet hodin se
  skloňuje přes `Plurals`, takže anglicky je `5 lessons`, česky `5 hodin`.
- **Oznámení**: `Za chvíli písemka: …`, `Za chvíli začíná …`,
  `Zítra píšeš písemku`, `Příští týden tě čeká písemka`, řádky s písemkou a
  domácím úkolem i `Hodně štěstí!` mají překladové klíče s parametry.
  `NotificationText` bere volitelný `context`; bez něj (v testech) vrací
  český fallback.
- **Nastavení**: `Konec 1. pololetí`, `konec roku`, `nenastaveno` a názvy zemí
  (`Česká republika` / `Czechia`, `Německo` / `Germany`, …) jdou z resources.
  `Country` má nově `labelRes`.
- **Obrazovky**: `Navázáno na …` u písemek a úkolů, `bez místnosti`,
  `učitel není zadán`, `Předmět`, `bez známky` v grafu vývoje známek a hláška
  `Přítomnost potvrzena u N hodin` jsou přeložené.

## Jak je to udělané

- České texty jsou v `tools/strings_cs.json`, anglické v
  `tools/translations_en.json`; `tools/generate_strings_xml.py` z nich generuje
  `res/values/strings*.xml` i `plurals`. Chybějící překlad padá na češtinu,
  nic nespadne.
- V UI se používá `stringResource`, v datech `context.getString` s českým
  fallbackem, v Compose obal `pluralLessons` / `pluralSubjects` / …
- `AppLocale` drží zvolený jazyk pro formátování data, času a čísel.

## Ověření

- 189 testů zelených (`:app:testDebugUnitTest`), `:app:lintDebug` bez nálezů.
- Testy ověřují český i anglický výstup plurálů a formát data
  (`CzechTest`), přepnutí jazyka v Nastavení bez pádu (`SettingsLanguageTest`)
  a texty oznámení a widgetů (`NotificationTextTest`, `WidgetContentTest`).
- Screenshoty v `assets/screenshots/` jsou přegenerované.
