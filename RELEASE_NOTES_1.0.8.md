# Školníček 1.0.8

Toto vydání přináší opravy z issue #10, více jazyků a zemí z issue #11 a první
verzi pro iPhone, iPad a Mac (iPhone aplikace) z issue #9.

## Android

### Widget už nikdy nezůstane na načítání (issue #10)
- Widgety Glance se vykreslí hned z posledního uloženého snapshotu, takže na ploše
  nevisí točící se kolečko ani při pomalém startu aplikace.
- Načítání dat má tvrdý timeout a při chybě se použije konkrétní stav
  (`Víkend`, `Bez výuky`, nejbližší školní den) místo prázdné obrazovky.
- Po chybě načtení dat se widget obnoví sám, jakmile jsou data k dispozici.
- Statický fallback layout je součástí `widget_*_info.xml`, takže launcher
  zobrazí rozvrh i před prvním během aplikace.

### Nálezy z GitHub Code scanningu (issue #10)
- **CWE-20:** písemky, úkoly i splněné úkoly mají v seznamu unikátní klíče
  (`ExamListKeys`), takže kolize ID nemůže shodit obrazovku Písemky.
- **CWE-400:** JSON soubory (synchronizace, záloha, párování) se čtou s limitem
  velikosti a při překročení se zobrazí česká chybová hláška místo pádu.
- **CWE-200:** export PDF do cache používá unikátní název souboru, takže
  opakovaný export nepřepíše URI, kterou už dostal dřívější příjemce.
- **CWE-345:** párovací soubor nese otisk obsahu svázaný s párovacím kódem;
  starší soubory bez otisku zůstávají importovatelné.

### Řazení předmětů (issue #10)
- Na obrazovce Předměty lze řadit podle názvu, průměru a absence.

### Více jazyků a zemí (issue #11)
- **Angličtina**: celé rozhraní je přeložené, jde přepnout v
  Nastavení → Vzhled → Jazyk rozhraní bez ztráty dat. Čeština zůstává výchozí
  i záložní jazyk a texty se berou ze zdrojů, ne z kódu.
- **Země a region**: svátky, školní volno a jarní prázdniny podle turnusu se
  počítají pro Česko, Slovensko,
  Polsko, Německo (spolkové země), Rakousko, Spojené státy a Velká Británie
  (Anglie, Wales, Skotsko, Severní Irsko).
- **Pohyblivé svátky** se počítají algoritmicky (Velikonoce, díkůvzdání,
  bank holidays), volno o víkendu se ve Velké Británii přesouvá na pracovní den.
- Neznámá země nebo jazyk se chovají jako Česko a čeština.
- U zemí, kde termíny školního volna vyhlašuje každý region jinak (PL, DE, AT,
  US, UK), aplikace počítá státní svátky a v kódu je `TODO` s chybějícím
  zdrojem; data se nevymýšlejí.

### Ostatní
- Nová tabulka nastavení `country` v databázi (migrace 6 → 7).
- Nové testy: `HolidayProvidersTest` (regrese českého kalendáře 2024–2027,
  každá země pro aktuální a následující školní rok) a `SecurityFixesTest`.

## iOS a iPadOS

- První verze nativní aplikace ve SwiftUI v adresáři `ios/`, stejná data jako
  Android (JSON záloha a párovací soubor).
- Rozvrh, písemky, předměty se známkami a průměrem, nastavení, onboarding a
  stejné výpočty (suplování, dvojhodinovky, docházka, prázdniny, citát dne).
- Vzhled se na iOS 26 přizpůsobí systému (Liquid Glass), na starších verzích
  používá materiály SwiftUI.
- Zdrojový projekt se generuje nástrojem XcodeGen (`ios/project.yml`).

### Instalace IPA
Přiložené `skolnicek-1.0.8-ios.ipa` je nepodepsané build pro zařízení
(arm64, iOS 17+). Podepsat ho lze v Xcode, AltStore nebo jiným nástrojem
s vlastním Apple ID. Aplikace pro iPhone i iPad má stejné Bundle ID
`cz.skolnicek.app` jako Android.

## Kontrolní součty

Soubory v tomto vydání: `skolnicek-1.0.8.apk` (Android 8.0+) a
`skolnicek-1.0.8-ios.ipa` (iOS/iPadOS 17+).
