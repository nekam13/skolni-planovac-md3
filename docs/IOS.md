# Školníček – iOS a iPadOS

Nativní aplikace pro iPhone a iPad ve Swiftu a SwiftUI. S Androidem sdílí datový
formát (JSON záloha a párovací soubor), ne kód.

## Požadavky

- macOS s Xcode 16 nebo novějším (iOS SDK 18+). Na iOS 26 se použije Liquid
  Glass, starší systémy dostanou materiály SwiftUI – kód je chráněný
  `#if compiler(>=6.2)`.
- [XcodeGen](https://github.com/yonaskolb/XcodeGen): `brew install xcodegen`.
- iOS/iPadOS 17.0 a novější, zařízení iPhone i iPad (`TARGETED_DEVICE_FAMILY = 1,2`).

## Sestavení

```sh
cd ios
xcodegen generate            # vytvoří Skolnicek.xcodeproj (negeneruje se do gitu)
swift test                   # modelové testy, běží i na Linuxu
open Skolnicek.xcodeproj     # ⌘R v simulátoru
```

Release build pro zařízení bez podpisu:

```sh
xcodebuild -project Skolnicek.xcodeproj -scheme Skolnicek \
  -configuration Release -sdk iphoneos -derivedDataPath build \
  CODE_SIGNING_ALLOWED=NO build
```

## Podepsání a instalace

Repozitář neobsahuje žádný Apple certifikát ani provisioning profile.

1. V Xcode otevři `Skolnicek.xcodeproj`, v targetu `Skolnicek` nastav
   `Signing & Capabilities` → vlastní tým a Bundle Identifier
   (`cz.skolnicek.app` je jen výchozí hodnota).
2. Pro vlastní zařízení zvol `⌘R`, pro distribuci `Product → Archive`.
3. Nezkušební instalace bez Apple Developer Programu jde přes AltStore nebo
   SideStore s vlastním Apple ID.

Přiložená IPA v GitHub Release je nepodepsaná (bez `_CodeSignature`), určená
k podepsání výše uvedeným postupem. CI ji sestavuje s
`CODE_SIGNING_ALLOWED=NO`, takže neobsahuje žádné credentials.

## Struktura

```
ios/
├── project.yml                  # XcodeGen specifikace (verze, Bundle ID, cíle)
├── Package.swift                # SPM manifest pro `swift test` na macOS i Linuxu
├── Skolnicek/
│   ├── App/                     # SkolnicekApp, RootView
│   ├── Model/                   # datový model, rozvrh, docházka, známky, zálohy
│   │   └── Holidays/            # HolidayProvider + CZ, SK, PL, DE, AT, US, UK
│   ├── Localization/            # L10n, české a anglické texty
│   ├── Store/                   # AppStore (obdoba Android repository)
│   ├── UI/                      # SwiftUI obrazovky a Glass vrstva
│   └── Resources/               # Assets.xcassets (ikona, akcent)
└── SkolnicekTests/              # modelové testy
```

## Lokalizace

Texty jsou v `Localization/CsStrings.swift` a `EnStrings.swift`. Klíč,
který v angličtině chybí, se bere z češtiny – aplikace nikdy nezobrazí prázdný
text. Jazyk se vybírá v `AppStore` (`language`) a `L10n` ho používá přes
`L10n.shared`.

## Přidání další země

1. Vytvoř `Model/Holidays/<Zeme>Holidays.swift` s implementací
   `HolidayProvider` (státní svátky, regionální svátky, školní volno).
2. Doplň zemi do `HolidayCatalog.countries` (kód, název, časové pásmo, regiony).
3. Přidej test do `SkolnicekTests/ModelTests.swift` pro aktuální a následující
   školní rok.
4. Uveď zdroj dat (ministerstvo školství) v komentáři třídy. Když termíny
   nejsou dostupné, vrať jen státní svátky a doplň `TODO` s chybějícím zdrojem –
   data se nevymýšlejí.
