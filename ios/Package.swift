// swift-tools-version:5.9
import PackageDescription

/// Modelová vrstva iOS aplikace jako Swift Package. Díky tomu jde doménová
/// logika (rozvrh, známky, svátky, záloha) spustit a otestovat i mimo Xcode.
let package = Package(
    name: "SkolnicekModel",
    platforms: [.iOS(.v17), .macOS(.v13)],
    products: [
        .library(name: "SkolnicekModel", targets: ["SkolnicekModel"]),
    ],
    targets: [
        .target(
            name: "SkolnicekModel",
            path: "Skolnicek",
            exclude: ["App", "Store", "UI"]
        ),
        .testTarget(
            name: "SkolnicekModelTests",
            dependencies: ["SkolnicekModel"],
            path: "SkolnicekTests"
        ),
    ]
)
