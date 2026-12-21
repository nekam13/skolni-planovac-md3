# Školníček

Nativní aplikace pro Android, iPhone a iPad pro rozvrh, suplování, známky, písemky, domácí úkoly, docházku a widgety na domovské obrazovce. Android je postavený na Kotlinu, Jetpack Compose a Material Design 3 Expressive, Apple verze na Swiftu a SwiftUI. Funguje offline, data drží v místní databázi a umí se synchronizovat přes JSON soubor ve složce SyncUp (Syncthing).

Aplikace mluví česky i anglicky (Nastavení → Vzhled → Jazyk rozhraní) a svátky i školní volno počítá pro Česko, Slovensko, Polsko, Německo, Rakousko, Spojené státy a Velkou Británii.

Původní webový/PWA prototyp zůstává v `legacy-web/` jako referenční implementace a zdroj formátu dat.

<p align="center">
  <img src="assets/feature-graphic.png" alt="Školníček – rozvrh, známky a písemky offline" width="100%">
</p>

<p align="center">
  <a href="https://github.com/nekam13/skolni-planovac-md3/releases/latest"><strong>Stáhnout APK</strong></a>
  ·
  <a href="https://github.com/nekam13/skolni-planovac-md3/releases/latest"><strong>Stáhnout iOS IPA</strong></a>
</p>

<p align="center">
  <a href="https://rookieenough.github.io/Orion-Data/app/?id=orbit%3Agithub.com%2Fnekam13%2Fskolni-planovac-md3"><img src="https://raw.githubusercontent.com/RookieEnough/Orion-Store/main/assets/orion-badge.png" alt="Get it on Orion Store"></a>
</p>

## Co aplikace umí

### Rozvrh
- Týdenní minikalendář (Po–Ne) s posunem po týdnech, tlačítkem `Dnes` a zvýrazněním vybraného dne.
- Výchozí rozvrh pro Po–Pá platný do konce školního roku.
- Volno a prázdniny, které pro daný den skryjí výuku. Výchozí rozvrh se přitom nikdy nepřepisuje.
- Státní svátky a školní prázdniny podle zvoleného kraje, včetně jarních prázdnin podle turnusu. Data se uloží offline a každý den lze ručně upravit.
- Rozbalovací `+` nabídne přidání hodiny i mimoškolní aktivity (ZUŠ, kroužky, tréninky). Aktivity se zobrazí v přehledu dne a nepočítají se do odučených hodin ani do docházky.
- Právě probíhající hodina je zvýrazněná tonálním akcentem a popiskem. Tlačítka docházky se u ní objeví až po skončení.
- Po skončení poslední hodiny lze jedním klepnutím potvrdit **Celý den přítomen**. Aplikace doplní jen nevyplněné hodiny a existující absence, pozdní příchody ani brzké odchody nepřepíše. Tlačítka se pak sbalí a dají se kdykoli znovu rozbalit.
- Suplování a praktika v detailu hodiny: změna předmětu, učitele, místnosti, času i zrušení hodiny. Změna platí jen pro vybraný den.
- Automatické dvojhodinovky: dvě po sobě jdoucí hodiny se stejným předmětem, učitelem a místností se spojí a skryje se mezi nimi přestávka.
- Přetahování prstem: hodinu lze přesunout na jinou hodinu dne, písemku na jiný den nebo k jiné hodině a v editoru výchozího rozvrhu lze přehazovat pořadí hodin.
- Zvonění a volné časování: časy všech deseti hodin (H0–H9) se nastavují na jednom místě, každá hodina nebo praktikum může mít vlastní čas.
- **Týdenní rozvrh do PDF:** akce v horní liště Rozvrhu a v Nastavení uloží nebo sdílí jednostránkové A4 na šířku s mřížkou Po–Pá, časy, předměty, učiteli, místnostmi, suplováním, odpadlými hodinami a legendou. PDF se kreslí lokálně a respektuje H0, dvojhodinovky i volno.

### Widgety
- Dva widgety na domovské obrazovce přes Jetpack Glance: **kompaktní** (aktuální nebo následující hodina, případně další školní den) a **denní** (rozvrh dne s časy, učiteli, učebnami, písemkami, úkoly a kroužky).
- Widgety se obnovují při každé změně dat, v 15minutovém intervalu a přesně na hranicích hodin a aktivit pomocí WorkManageru. Nepotřebují otevřenou aplikaci ani připojení k internetu.

### Známky
- Známky `1` až `5` včetně mínus (`1-` až `4-`), kde mínus znamená `+0,5` stupně.
- Volitelná hvězdička `*`, která se zobrazí u známky, ale neovlivní průměr.
- Váha `1` až `10` a automatický vážený průměr pro každý předmět i celkově.
- Barva předmětu se deterministicky počítá hashem z celého názvu, takže je vždy stejná a čitelná v light i dark režimu.

### Předměty, trendy a docházka
- Obrazovka **Předměty** s celkovým váženým průměrem a dvěma vodorovně posuvnými kartami: **Vývoj známek** (týden/měsíc, filtr předmětu, graf průměrů) a **Přehled absence** (odučené hodiny, absence, procenta, pozdní a brzké odchody, 30denní kalendářní teplotní mapa). Ukazatel stránky je vidět pod kartami.
- Dlaždice všech předmětů s průměrem, absencí a počtem známek. Na tabletu se seznam a detail zobrazí vedle sebe.
- Pod obsahem obrazovek Rozvrh, Písemky, Předměty i v detailu předmětu je jemný **citát dne**. Běžné dny mají 10 citátů pro každý den v týdnu, prázdniny 20 a státní svátky 28. října a 17. listopadu 5 vlastních citátů. Výběr je stabilní celý den.
- Akce **Přidat předmět** je až pod posledním předmětem, protože se nepoužívá každý den. Plovoucí `+` nabízí jen časté akce: přidat známku a přidat absenci.
- Detail předmětu: známky s poznámkou, výsledné známky z vysvědčení za obě pololetí, přehled absence, teplá mapa posledních 30 dní a předvídač průměru (`What if`).
- Graf vývoje průměru za posledních 8 týdnů nebo měsíců, volitelně filtrovaný podle předmětu.
- Docházka se počítá z reálného rozvrhu, takže respektuje volno, suplování, praktika i odpadlé hodiny. Podporuje absenci, pozdní příchod, brzký odchod a plánovanou absenci dopředu.
- Rychlé označení docházky přímo u hodiny v rozvrhu. Plánovaná absence se zapíše do budoucích hodin a po daném dni se započítá do přehledu.
- Nastavitelný práh absence v procentech a rozsah výpočtu (aktuální pololetí nebo celý školní rok).

### Písemky a domácí úkoly
- Písemka i domácí úkol se vážou k předmětu a datu. Automaticky se přichytí k hodině daného předmětu v daný den.
- Když má předmět ten den více hodin, lze vybrat konkrétní hodinu. U dvojhodinovky se použije celé časové rozpětí.
- Při suplování se vazba dynamicky přepočítá. Když předmět ten den nemá hodinu, aplikace to jasně označí.
- Po zadání známky se známka zapíše k předmětu a písemka se přesune mezi dokončené.
- Domácí úkol lze odškrtnout přímo v rozvrhu nebo v přehledu Písemky. Splněné úkoly se přesunou do archivu.
- Dvoufázové připomenutí písemky: o předcházejícím víkendu a znovu den předem.

### Upozornění
- Nativní Android notifikace s runtime oprávněním `POST_NOTIFICATIONS` na Androidu 13+.
- Připomenutí před každou hodinou podle nastaveného předstihu. Respektuje volno, suplování i odpadlé hodiny.
- Plánování běží na pozadí přes WorkManager, takže upozornění dorazí i při zavřené aplikaci. Po změně rozvrhu, suplování, volna nebo písemek se plán přepočítá.

### Synchronizace a záloha
- Primární úložiště je Room databáze v zařízení.
- V Nastavení → Synchronizace lze vybrat JSON soubor nebo celou složku spravovanou SyncUpem přes Storage Access Framework. Oprávnění se ukládá trvale (`takePersistableUriPermission`).
- Změny se do souboru zapisují s debounce a zámkem proti souběžnému zápisu. Když SyncUp stáhne novější soubor z jiného zařízení, aplikace ho načte.
- Konflikty se řeší podle časového razítka `updatedAt` a revize. Stav synchronizace je vidět v Nastavení: *Připojeno k souboru*, *Synchronizováno*, *Čeká na změnu*, *Konflikt*, *Chyba přístupu k souboru*, *Pouze lokálně*.
- Export a import čitelné JSON zálohy, párovací kód pro jednorázový přenos mezi zařízeními.

### Vzhled a data
- Úvodní průvodce ve třech krocích: **Vzhled** (motiv, Material You, akcent), **Zvonění, rozvrh a oblast** (H0–H9, vzorová data nebo JSON, kraj pro svátky a prázdniny) a **Sledování absence** (zapnutí, pololetí/školní rok, práh v %). Průvodce lze kdykoli spustit znovu v Nastavení.
- Material 3 Expressive s oficiálními komponentami, expresivním pohybem, expresivními tvary (`MaterialShapes`) a tonálními plochami bez zbytečných rámečků.
- Adaptivní rozvržení: na tabletech a širokých displejích se místo spodní lišty použije `NavigationRail` a obsah se rozdělí do dvou sloupců. Nastavení má omezenou šířku pro čitelnost.
- Dynamické barvy Material You na Androidu 12+ jsou výchozí a skutečně se načítají z tapety. Na starších verzích se použije modrozelená Material 3 paleta; vlastní akcent lze zvolit po vypnutí dynamických barev.
- Volba režimu motivu (Systém / Světlý / Tmavý) a akcentové barvy.
- Nastavení je rozdělené na hlavní přehled s rychlými přepínači a čtyři přehledné podstránky: **Vzhled a zvonění**, **Docházka a prázdniny**, **Synchronizace a záloha** a **Školní rok a aplikace**. Z každé se vrátíš tlačítkem zpět nebo systémovým gestem.
- Žádné emoji v UI, pouze ikony `androidx.compose.material.icons`.
- Tlačítko **Smazat vzor** s potvrzovacím dialogem odstraní ukázková data (předměty, hodiny, známky, písemky, domácí úkoly, docházku, výsledné známky, prázdniny, ukázkové suplování i kroužky) a nechá čistý prostor pro vlastní rozvrh. Uživatelská data zůstanou.
- Tlačítko **Smazat vše** provede úplný reset.
- **Pololetí:** přepínání 1. a 2. pololetí s nastavitelným datem přelomu. Známky a písemky aktuálního pololetí se archivují, nové pololetí začíná s čistým průměrem. Rozvrh, suplování, prázdniny a zvonění zůstávají.
- **Nový školní rok:** archivuje staré známky a písemky a umožní přenést předměty, zvonění i výchozí rozvrh, nebo začít čistě.
- **Import rozvrhu z JSON:** sloučí předměty a hodiny z existující zálohy, ale známky, písemky a aktuální pololetí nechá být.
- **Nultá hodina H0:** je dostupná ve zvonění, ve výchozím rozvrhu i v úpravách hodin a používá stejný čas jako H0 ve zvonění.

## Obrazovky

| Rozvrh | Písemky |
| --- | --- |
| ![Rozvrh](assets/screenshots/01-rozvrh.png) | ![Písemky](assets/screenshots/02-pisemky.png) |

| Předměty | Nastavení |
| --- | --- |
| ![Předměty](assets/screenshots/03-predmety.png) | ![Nastavení](assets/screenshots/04-nastaveni.png) |

| Detail předmětu | Uvítání a průvodce |
| --- | --- |
| ![Detail předmětu](assets/screenshots/06-predmet.png) | ![Uvítání](assets/screenshots/05-uvitani.png) |

| Vývoj známek a absence | Kroužky v rozvrhu |
| --- | --- |
| ![Vývoj známek](assets/screenshots/03-predmety.png) | ![Kroužky](assets/screenshots/11-rozvrh-aktivity.png) |

| Přehled absence | Rozbalovací akce rozvrhu |
| --- | --- |
| ![Přehled absence](assets/screenshots/09-predmety-absence.png) | ![Akce rozvrhu](assets/screenshots/10-rozvrh-fab.png) |

| Oblast a prázdniny | Sledování absence v průvodci |
| --- | --- |
| ![Oblast](assets/screenshots/12-uvitani-oblast.png) | ![Sledování absence](assets/screenshots/13-uvitani-absence.png) |

| Nastavení podle oblastí | Vzhled a zvonění |
| --- | --- |
| ![Oblast v nastavení](assets/screenshots/14-nastaveni-oblast.png) | ![Vzhled a zvonění](assets/screenshots/16-nastaveni-vzhled.png) |

| Citát dne | |
| --- | --- |
| ![Citát dne](assets/screenshots/15-citat-dne.png) | |

## Apple platformy

V adresáři `ios/` je nativní aplikace pro iPhone a iPad (iOS/iPadOS 17 a novější) ve Swiftu a SwiftUI. S Androidem sdílí datový formát – JSON zálohu a párovací soubor – takže data lze mezi platformami přenést.

- `ios/Skolnicek/Model/` obsahuje datový model, rozvrh, docházku, známky, prázdniny pro sedm zemí a lokalizaci (`cs`/`en`).
- `ios/Skolnicek/UI/` a `ios/Skolnicek/App/` obsahují SwiftUI obrazovky. Na iOS 26 používají Liquid Glass, na starších systémech materiály SwiftUI.
- `ios/project.yml` je specifikace pro [XcodeGen](https://github.com/yonaskolb/XcodeGen). Projekt se generuje příkazem `xcodegen generate` a nevkládá se do gitu.
- `ios/SkolnicekTests/` pokrývá modelové výpočty a běží i na Linuxu přes `swift test`.

Postup sestavení a podepsání je v [`docs/IOS.md`](docs/IOS.md).

## Architektura

```
app/src/main/java/cz/skolnicek/app/
├── MainActivity.kt, SkolnicekApp.kt, AppContainer.kt
├── data/
│   ├── model/        # doménové modely, výpočty, barvy, zálohy, vzorová data
│   ├── db/           # Room entity, DAO a databáze
│   ├── prefs/        # DataStore (motiv, synchronizace, notifikace)
│   ├── repo/         # AppRepository – jediný zdroj pravdy
│   └── sync/         # SyncManager – JSON soubor, konflikty, SAF
├── notify/           # kanály, plánovač, WorkManager workery
├── widget/           # Glance widgety, jejich obsah a obnovovací worker
├── ui/
│   ├── theme/        # Material 3 téma a dynamické barvy
│   ├── components/   # karty, kalendář, přetahování, dialogy
│   ├── dialogs/      # editory hodin, písemek, známek, předmětů, zvonění
│   ├── screens/      # Rozvrh, Písemky, Předměty, Detail předmětu, Nastavení
│   ├── AppRoot.kt    # adaptivní navigace (lišta/rail) a snackbary
│   └── MainViewModel.kt
└── util/Czech.kt     # české skloňování a formátování
```

Tok dat: Compose obrazovky → `MainViewModel` → `AppRepository` → Room. Repository po každé změně zvýší revizi, uloží `updatedAt`, upozorní `SyncManager` a přepočítá notifikace. UI odebírá `StateFlow<UiState>`.

## Formát dat

JSON záloha je obousměrně kompatibilní s webovým prototypem v `legacy-web/`; web používá stejná pravidla pro pololetí, hvězdičku, H0, docházku, aktivity i kraj. Obsahuje `version`, `subjects`, `schedule`, `exceptions`, `holidays` (s volitelným zdrojem), `grades` (včetně volitelné poznámky), `exams`, `homework`, `attendance`, `reportGrades`, `activities` a `settings` (konec školního roku, kraj, turnus jarních prázdnin, zvonění, notifikace, docházka). Starší zálohy bez novějších polí se načtou s prázdnými seznamy a výchozím nastavením. Novější pole (`updatedAt`, `revision`) jsou volitelná, takže starší zálohy jdou naimportovat. Import ověřuje data před zápisem: formát data, časy, rozsah známek, váhy, existenci předmětů a rozsah prahu absence.

## Sestavení

Požadavky: JDK 17 nebo 21, Android SDK s platformou 37.1 a build-tools 36.0.0, Gradle 9.9.4.

```sh
# debug APK
./gradlew :app:assembleDebug

# lokální ověření release buildu (bez keystore.properties použije debug podpis)
./gradlew :app:assembleRelease

# unit testy a Compose smoke testy
./gradlew :app:testDebugUnitTest
```

Výstup: `app/build/outputs/apk/release/app-release.apk`.

Veřejný release APK se už nesestavuje ručně. Push tagu `v*` spustí GitHub Actions workflow [`.github/workflows/release.yml`](.github/workflows/release.yml), který z repository secrets (`SIGNING_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) připraví release keystore, spustí testy a `:app:assembleRelease`, APK podepíše release klíčem a přiloží ho jako `skolnicek-<verze>.apk` k GitHub Release. Dočasný keystore i `keystore.properties` workflow vždy smaže.

Lokální build bez `keystore.properties` použije debug podpis jen pro vývoj. Soubor ani keystore nejsou v repozitáři a `.gitignore` kryje `*.keystore`, `*.jks` i `keystore.properties`.

## Testy

- 178 JVM a Robolectric testů: výpočty známek a simulovaný průměr, barvy předmětů, rozvrh a suplování, zálohy, vzorová data, domácí úkoly, docházka, doporučování učitelů a místností, trendy známek, Room repository přes Robolectric, Compose smoke testy obrazovek, generování screenshotů a týdenní PDF model.
- Testy pokrývají i svátky a prázdniny všech sedmi zemí (`HolidayProvidersTest`), včetně regrese českého kalendáře pro roky 2024–2027 proti `CzechCalendar`.
- Testy pokrývají import webového JSON, mazání vzorových dat, vazbu písemek a úkolů na hodiny, výběr konkrétní hodiny, chování při volnu, turnusy jarních prázdnin, výběr citátu dne a obsah obou widgetů.

## Omezení

- Apple verze je nová a vychází ze stejného modelu jako Android; pokrývá rozvrh, písemky, předměty, známky, nastavení a onboarding. Widgety, upozornění a PDF export jsou zatím jen na Androidu.
- Aplikace neobsahuje vlastní server ani cloud. Synchronizace stojí na souboru, který přenáší SyncUp/Syncthing.
- Upozornění plánuje systém. Přesný čas doručení může ovlivnit úsporný režim baterie.
- Repozitář neobsahuje emulátor; APK je ověřené sestavením, jednotkovými testy, Robolectric testy a Compose testy.
