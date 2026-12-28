#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
ndk="${ANDROID_NDK_HOME:-${ANDROID_HOME:?}/ndk/27.2.12479018}"
case "$(uname)" in
  Darwin) host=darwin-x86_64 ;;
  Linux) host=linux-x86_64 ;;
  *) echo "Build Android native libraries with Linux or macOS" >&2; exit 1 ;;
esac
bin="$ndk/toolchains/llvm/prebuilt/$host/bin"
out=../app/build/generated/wallScene
mkdir -p "$out"
rustc --edition 2021 --test scene.rs -o ../app/build/test-scene
../app/build/test-scene
build(){
    local abi=$1 target=$2 compiler=$3
    mkdir -p "$out/$abi"
    rustc --edition 2021 --target "$target" --crate-type staticlib -C opt-level=3 -C panic=abort -C relocation-model=pic scene.rs -o "../app/build/$abi.a"
    "$bin/${compiler}26-clang" -shared -O2 -Wl,-z,max-page-size=16384 -Wl,--gc-sections -Wl,--exclude-libs,ALL -Wl,--no-undefined -s bridge.c "../app/build/$abi.a" -ldl -lm -llog -o "$out/$abi/libwallscene.so"
    "$bin/llvm-nm" -D "$out/$abi/libwallscene.so" | grep ' T Java_com_cinnamley_pawisland_WallScene_frame$'
}
build arm64-v8a aarch64-linux-android aarch64-linux-android
build armeabi-v7a armv7-linux-androideabi armv7a-linux-androideabi
build x86_64 x86_64-linux-android x86_64-linux-android
build x86 i686-linux-android i686-linux-android
