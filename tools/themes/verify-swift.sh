#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
apple=${CHINENDAR:-../Chinendar}
export DEVELOPER_DIR="${DEVELOPER_DIR:-/Applications/Xcode.app/Contents/Developer}"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
# Use the Apple Codable models, excluding the iOS-only UIFont accessors on macOS.
{
    cat "$apple/Shared/Utilities.swift"
    sed '/^struct CalendarConfigure:/,$d' "$apple/Shared/DataModel/DataStructs.swift"
    sed -n '/^typealias WatchLayout/,/^}/p' "$apple/iOS/Layout.swift" | sed '/    var textFont:/,/    private enum CodingKeys:/{ /    private enum CodingKeys:/!d; }'
    cat <<'SWIFT'
for path in CommandLine.arguments.dropFirst() {
    let source = try Data(contentsOf: URL(fileURLWithPath: path))
    let theme = try WatchLayout(fromData: source)
    let encoded = try theme.encode()
    let copy = try WatchLayout(fromData: encoded)
    precondition(copy == theme)
    print("OK", path, theme.baseLayout.offsets.watchSize)
}
SWIFT
} > "$tmp/main.swift"
swift -module-cache-path "$tmp/cache" "$tmp/main.swift" app/src/main/resources/ios-layout.json "$@"
