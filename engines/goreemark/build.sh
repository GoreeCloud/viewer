#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Usage: build.sh host | android
# host     builds the library for JVM tests on this computer (needs JAVA_HOME)
# android  builds arm64-v8a and x86_64 (needs ANDROID_NDK_ROOT and the Rust targets)
set -euo pipefail
cd "$(dirname "$0")"
toolchain=+1.99.1
flags=(-shared -fPIC -O2 -Wall -Wextra -Werror -Wl,--no-undefined -Wl,-z,relro,-z,now -Wl,--exclude-libs,ALL)
case "${1:-}" in
host)
  cargo $toolchain build --release --locked
  mkdir -p out/host
  cc "${flags[@]}" -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/linux" jni.c \
    "${CARGO_TARGET_DIR:-target}/release/libviewer_goreemark.a" -lm -lpthread -ldl -o out/host/libviewer_goreemark.so
  ;;
android)
  bin="$ANDROID_NDK_ROOT/toolchains/llvm/prebuilt/linux-x86_64/bin"
  for pair in arm64-v8a:aarch64-linux-android x86_64:x86_64-linux-android; do
    abi=${pair%%:*}; target=${pair#*:}
    linker="$bin/${target}26-clang"
    key=$(echo "$target" | tr 'a-z-' 'A-Z_')
    env "CARGO_TARGET_${key}_LINKER=$linker" "CC_${target//-/_}=$linker" "AR_${target//-/_}=$bin/llvm-ar" \
      cargo $toolchain build --release --locked --target "$target"
    mkdir -p "out/jniLibs/$abi"
    # 16 KiB alignment is required by newer Android devices.
    "$linker" "${flags[@]}" -Wl,-z,max-page-size=16384 -s jni.c \
      "${CARGO_TARGET_DIR:-target}/$target/release/libviewer_goreemark.a" -llog -o "out/jniLibs/$abi/libviewer_goreemark.so"
    "$bin/llvm-readelf" -lW "out/jniLibs/$abi/libviewer_goreemark.so" | awk '/LOAD/ && $NF != "0x4000" {exit 1}'
  done
  ;;
*) echo "Usage: build.sh host | android" >&2; exit 2 ;;
esac
