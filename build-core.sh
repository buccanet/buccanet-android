#!/bin/zsh
# Builds the Rust core from vendor/buccanet for Android (arm64 devices and emulators), generates
# the Kotlin bindings and renders the launcher icons. Output is rebuilt, never committed.
set -euo pipefail
APP=$(cd "$(dirname "$0")" && pwd)
CORE=$APP/vendor/buccanet
MAIN=$APP/app/src/main
export ANDROID_NDK_HOME=${ANDROID_NDK_HOME:-/opt/homebrew/share/android-commandlinetools/ndk/27.1.12297006}
cd $CORE
# The build folder as Cargo resolves it: CARGO_TARGET_DIR, a .cargo/config.toml above, or target/.
BUILT=$(cargo metadata --no-deps --format-version 1 | jq -r .target_directory)
# The Android library keeps its symbol table, which the core's release profile strips: the Android build strips the
# library it packs and puts the symbols in the release bundle for Google Play's crash reports (app/build.gradle.kts).
CARGO_PROFILE_RELEASE_STRIP=false cargo ndk -t arm64-v8a -o $MAIN/jniLibs build -p buccanet-ffi --release
cargo build -p buccanet-ffi --release
cargo run -q -p buccanet-ffi --bin uniffi-bindgen -- generate \
  --library $BUILT/release/libbuccanet_ffi.dylib --language kotlin --config $APP/uniffi.toml --out-dir $MAIN/generated
uv run $CORE/design/logo/build-icons.py android $APP
echo "built the Android core, Kotlin bindings and launcher icons"
