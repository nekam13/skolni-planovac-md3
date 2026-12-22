# Školníček 1.1.0

Toto vydání přidává školní akce (nezapočtenou absenci), dokončuje
zrovnoprávnění iOS a iPadOS s Androidem a přináší audit UX, datové
kompatibility a bezpečnosti.

Vydané soubory: `skolnicek-1.1.0.apk` pro Android a `skolnicek-1.1.0-ios.ipa`
pro iPhone a iPad. Balíček zůstává `cz.skolnicek.app`.

## Školní akce a nezapočtená absence

- **Android i iOS**: výlet, exkurze, lyžařský kurz nebo soutěž jde zadat jako
  školní akci s názvem, volitelnou poznámkou a rozsahem. Rozsah je buď celý
  den až několik dnů, nebo konkrétní hodiny v jednom dni.
- Akce se zobrazuje přímo v rozvrhu u dotčených hodin a dnů, vizuálně odlišená
  od výuky i od skutečné absence. Výchozí rozvrh zůstává beze změny.
- Hodiny pokryté akcí se **nepočítají jako zameškané** a nezvyšují procento
  absence. Přehled docházky je vede jako „nezapočteno“.
- Data se ukládají do nové tabulky `school_actions` (Room migrace 7 → 8).
  JSON záloha, synchronizace i párovací soubor nesou nové pole `schoolActions`
  a staré zálohy bez něj se načtou bez chyby.

## iOS a iPadOS jako Android

- **Záloha JSON**: výběr souboru, validace, import i export ve stejném formátu
  jako Android, včetně `periodId`, školních akcí, hvězdičkových známek
  a docházky. Import má limit 20 MB a kontrolu duplicitních ID.
- **Výchozí rozvrh**: přidání, úprava a mazání hodin i zvonění, s validací času
  a volbou prvního volného slotu.
- **Suplování**: úprava hodiny, odpadlá hodina, přesun i mimořádná hodina.
  Změny se vážou k datu a nikdy nepřepisují výchozí rozvrh.
- **Předměty, známky, písemky a úkoly**: plné formuláře pro přidání, úpravu
  a mazání, váha známky, hvězdička vyloučená z průměru, průměry a vysvědčení.
- **Docházka**: ruční zápis k předmětu a hodině, úprava, mazání, plánovaná
  absence i přehled se stejným chováním jako na Androidu.
- Chyby importu, exportu i neplatné vstupy hlásí srozumitelnou zprávu v češtině
  nebo angličtině; žádné tlačítko nezůstává bez odezvy.

## Audit a opravy

- Opravena validace JSON překladů a doplněny chybějící české i anglické texty.
- Sjednoceno počítání absence: hodiny školní akce se do celkového počtu
  ani do zameškaných hodin vůbec nezahrnují, takže přidání akce procento
  absence neovlivní.
- Odstraněny mrtvé parametry a duplicitní stavy ve formulářích, doplněny
  `contentDescription` a čitelné stavy v light i dark režimu.
- Importovaná data se validují před zápisem, soubory se čtou s limitem velikosti
  a export přes souborový systém ošetřuje chybu i zrušení.
- Databázové migrace zachovávají stávající data; starší záznamy bez `periodId`
  nebo `schoolYear` se při načtení přiřadí aktuálnímu období.

## Ověření

- Android: `:app:testDebugUnitTest` (200 testů), `:app:lintDebug`
  a `:app:assembleRelease` prošly.
- iOS: `swift test` nad modelem prošel (21 testů), včetně nových testů školních
  akcí a kompatibility staré zálohy. Aplikace se sestavuje v CI na macOS.
