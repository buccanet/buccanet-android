#!/bin/zsh
# Builds the Rust core from vendor/buccanet for Android (arm64 devices and emulators), generates
# the Kotlin bindings and renders the launcher icons. Output is rebuilt, never committed.
set -euo pipefail
APP=$(cd "$(dirname "$0")" && pwd)
CORE=$APP/vendor/buccanet
MAIN=$APP/app/src/main
BUILT=${CARGO_TARGET_DIR:-$CORE/target}
export ANDROID_NDK_HOME=${ANDROID_NDK_HOME:-/opt/homebrew/share/android-commandlinetools/ndk/27.1.12297006}
cd $CORE
cargo ndk -t arm64-v8a -o $MAIN/jniLibs build -p buccanet-ffi --release
cargo build -p buccanet-ffi --release
cargo run -q -p buccanet-ffi --bin uniffi-bindgen -- generate \
  --library $BUILT/release/libbuccanet_ffi.dylib --language kotlin --config $APP/uniffi.toml --out-dir $MAIN/generated
uv run $CORE/design/logo/build-icons.py android $APP
echo "built the Android core, Kotlin bindings and launcher icons"
