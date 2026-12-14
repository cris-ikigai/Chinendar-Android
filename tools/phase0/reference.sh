#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
export DEVELOPER_DIR="${DEVELOPER_DIR:-/Applications/Xcode.app/Contents/Developer}"
apple=${CHINENDAR:-../Chinendar}
paths=("$HOME"/Library/Developer/Xcode/DerivedData/Chinendar-*/SourcePackages/checkouts/CelestialSystem)
celestial=${CELESTIAL:-${paths[0]}}
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp/Tests/Reference" "$tmp/CelestialSystem"
git -C "$apple" archive c50e21bddc0dc5a6b1e1fe3afedb82f7ce846908 Shared/DataModel/Calendar.swift Shared/DataModel/LocationManager.swift Shared/Utilities.swift Shared/Locale.swift Chinendar-Tests/Chinendar_Tests.swift | tar -x -C "$tmp"
git -C "$celestial" archive 68b97bfca31a2fc0ba963a66f831afa5b23658f8 Package.swift Sources Tests | tar -x -C "$tmp/CelestialSystem"
cp "$tmp"/{Shared/DataModel/Calendar,Shared/Utilities,Shared/Locale,Chinendar-Tests/Chinendar_Tests}.swift "$tmp/Tests/Reference/"
sed -n '/^struct GeoLocation:/,/^}/p' "$tmp/Shared/DataModel/LocationManager.swift" > "$tmp/Tests/Reference/GeoLocation.swift"
cp tools/phase0/Export.swift "$tmp/Tests/Reference/"
cat > "$tmp/Package.swift" <<'SWIFT'
// swift-tools-version: 6.2
import PackageDescription
let package = Package(name: "Oracle", platforms: [.macOS(.v26)],
    dependencies: [.package(path: "CelestialSystem")],
    targets: [.testTarget(name: "Reference", dependencies: ["CelestialSystem"])])
SWIFT
export OUTPUT="$tmp" CLANG_MODULE_CACHE_PATH="$tmp/clang"
swift test --package-path "$tmp" --disable-sandbox --cache-path "$tmp/cache"
cp "$tmp"/{events,calendar,boundaries,sky}.csv docs/reference/
