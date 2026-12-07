// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "HeirMac",
    platforms: [
        .macOS(.v14),
    ],
    products: [
        .library(
            name: "HeirMacCore",
            targets: ["HeirMacCore"]
        ),
        .executable(
            name: "HeirMac",
            targets: ["HeirMac"]
        ),
    ],
    targets: [
        .target(
            name: "HeirMacCore",
            dependencies: [],
            linkerSettings: [
                .linkedFramework("AppKit"),
                .linkedFramework("ApplicationServices"),
                .linkedFramework("Carbon"),
                .linkedFramework("CoreGraphics"),
                .linkedFramework("CoreImage"),
                .linkedFramework("Network"),
                .linkedFramework("Security"),
                .linkedFramework("WebKit"),
            ]
        ),
        .executableTarget(
            name: "HeirMac",
            dependencies: ["HeirMacCore"],
            linkerSettings: [
                .linkedFramework("AppKit"),
                .linkedFramework("SwiftUI"),
                .linkedFramework("WebKit"),
            ]
        ),
        .testTarget(
            name: "HeirMacCoreTests",
            dependencies: ["HeirMacCore"]
        ),
    ]
)
