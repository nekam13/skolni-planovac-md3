# Školníček 1.0.9

Toto vydání opravuje pád při přepnutí jazyka, dokončuje požadavky z issue #11
(plurály a formátování data podle jazyka) a doplňuje do verze pro iOS a iPadOS
všechno, co umí Android.

Vydané soubory: `skolnicek-1.0.9.apk` pro Android a `skolnicek-1.0.9-ios.ipa`
pro iPhone a iPad. Balíček zůstává `cz.skolnicek.app`.

## Oprava pádu při přepnutí jazyka (Android)

- Přepínač jazyka v **Nastavení → Vzhled a zvonění → Jazyk rozhraní** už neshodí
  aplikaci. Jazyk se zapíše do synchronního úložiště dřív, než se aktivita znovu
  vytvoří, takže nová aktivita startuje rovnou ve zvoleném jazyce.
- Nastavení zůstanou po přepnutí otevřená na stejné podstránce a jsou hned
  přeložená. Ověřuje to test `SettingsLanguageTest`.
- `LanguagePreference` je jediné místo, kde se jazyk čte i zapisuje; `AppLocale`
  drží stejný jazyk pro formátování data, času a čísel.

## Do dokončení issue #11 (i18n)

- **Plurály v jazyce aplikace**: `hodina/hodiny/hodin`, `předmět/předměty/předmětů`,
  `známka/známky/známek`, `písemka/písemky/písemek`, `domácí úkol/domácí úkoly/domácích úkolů`,
  `den/dny/dní`, `aktivita/aktivity/aktivit` a `záznam/záznamy/záznamů` jsou
  v `plurals` (`unit_*`) s anglickými protějšky. Počty v rozvrhu, předmětech,
  písemkách, uvítací větě i widgetech se skloňují podle zvoleného jazyka.
- **Formátování data a času** jde přes `Czech` s locale aplikace. Čeština používá
  dosavadní české vzory (`2. března 2026`), angličtina systémový lokalizovaný
  formát (`March 2, 2026`). Názvy dnů se v angličtině berou z `DayOfWeek`.
- **Widgety** dostávají stavy `Víkend`, `Bez výuky` a `Data nejsou dostupná`
  z resources, takže je vidět i v angličtině; český text zůstává fallback.
- **H0 a relativní čas** (`před 15 min`, `právě teď`, `zatím nikdy`) jsou
  v resources místo napevno v kódu.
- Generátor `tools/generate_strings_xml.py` umí `plurals`; české texty jsou
  v `tools/strings_cs.json`, anglické v `tools/translations_en.json`.
  Chybějící překlad pořád padá na češtinu.

## iOS a iPadOS

- **Nastavení jako na Androidu**: přehled s rychlými přepínači a podstránkami
  Vzhled, Synchronizace a záloha, Výchozí rozvrh, Prázdniny, Docházka, Oznámení
  a Školní rok. Přehled zůstává otevřený i po změně jazyka.
- **Výchozí rozvrh**: zvonění (přidání, úprava, mazání) a hodiny pro jednotlivé
  dny včetně učitele, místnosti a času. Suplování se do výchozího rozvrhu nikdy
  nezapisuje.
- **Synchronizace**: `SyncManager` zapisuje JSON přes souborové úložiště
  s bezpečnostním rozsahem (bookmark), řeší konflikty podle času poslední změny
  a používá debounce, takže se neukládá při každém stisku klávesy.
- **Připomínky**: `ReminderScheduler` plánuje oznámení na hodiny a písemky
  lokálně přes `UserNotifications`, včetně volby, kolik minut před hodinou
  se má připomenout.
- **Prázdniny**: země, region, jarní turnus a ruční volno s možností obnovit
  kalendář; ruční volno se obnovením nesmaže.
- **Docházka**: rozsah, limit absence, rychlé označení dneška jako přítomného.
- **Školní rok**: konec roku, pololetí a archivace do nového roku s volbou
  přenést předměty.
- Nové texty mají klíče v `CsStrings` i `EnStrings`, takže obrazovky jsou
  přeložené do češtiny i angličtiny.

## Ověření

- Android: 189 testů zelených (`:app:testDebugUnitTest`), včetně nových testů
  `CzechTest` (plurály, formátování data, relativní čas) a `SettingsLanguageTest`.
- iOS: `swift test` nad modelem (`Day.clock`, převod času, zvonění) a build
  aplikace v CI na macOS.
