#!/usr/bin/env bash
# Build ffmpeg + ffprobe (libx264, libmp3lame, libass) dan QuickJS (JS runtime yt-dlp) untuk Android.
# Hasilnya ditaruh sebagai jniLibs supaya bisa dieksekusi dari nativeLibraryDir:
#   android/app/src/main/jniLibs/<abi>/libffmpeg.so, libffprobe.so, libqjs.so
#
# Pakai: ANDROID_NDK_HOME=/path/ndk scripts/android/build-natives.sh arm64-v8a [x86_64]
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
NDK="${ANDROID_NDK_HOME:-${ANDROID_NDK_LATEST_HOME:-}}"
[ -d "$NDK" ] || { echo "ANDROID_NDK_HOME belum di-set" >&2; exit 1; }
API=24
WORK="${NATIVE_WORK:-$ROOT/.android-natives}"
SRC="$WORK/src"
JOBS="$(nproc 2>/dev/null || echo 4)"
TC="$NDK/toolchains/llvm/prebuilt/linux-x86_64"

FFMPEG_V=7.1.1
FREETYPE_V=2.13.3
FRIBIDI_V=1.0.16
LIBASS_V=0.14.0  # versi terakhir yang HarfBuzz-nya opsional
LAME_V=3.100
QJS_V=0.18.0

mkdir -p "$SRC"
fetch() {  # url file
  [ -s "$SRC/$2" ] || curl -fL --retry 4 --retry-delay 3 -o "$SRC/$2" "$1"
}
fetch "https://ffmpeg.org/releases/ffmpeg-$FFMPEG_V.tar.xz" ffmpeg.tar.xz
fetch "https://download.savannah.gnu.org/releases/freetype/freetype-$FREETYPE_V.tar.xz" freetype.tar.xz
fetch "https://github.com/fribidi/fribidi/releases/download/v$FRIBIDI_V/fribidi-$FRIBIDI_V.tar.xz" fribidi.tar.xz
fetch "https://github.com/libass/libass/releases/download/$LIBASS_V/libass-$LIBASS_V.tar.xz" libass.tar.xz
fetch "https://downloads.sourceforge.net/project/lame/lame/$LAME_V/lame-$LAME_V.tar.gz" lame.tar.gz
fetch "https://code.videolan.org/videolan/x264/-/archive/stable/x264-stable.tar.bz2" x264.tar.bz2
fetch "https://github.com/quickjs-ng/quickjs/archive/refs/tags/v$QJS_V.tar.gz" quickjs.tar.gz

build_abi() {
  local ABI="$1" HOST ARCH CPU ASM_FLAGS=()
  case "$ABI" in
    arm64-v8a) HOST=aarch64-linux-android; ARCH=aarch64; CPU=armv8-a ;;
    x86_64)    HOST=x86_64-linux-android;  ARCH=x86_64;  CPU=x86-64; ASM_FLAGS=(--disable-asm) ;;
    *) echo "ABI tidak didukung: $ABI" >&2; exit 1 ;;
  esac
  local B="$WORK/build-$ABI" P="$WORK/prefix-$ABI"
  rm -rf "$B"; mkdir -p "$B" "$P"
  export CC="$TC/bin/$HOST$API-clang" CXX="$TC/bin/$HOST$API-clang++"
  export AR="$TC/bin/llvm-ar" RANLIB="$TC/bin/llvm-ranlib" STRIP="$TC/bin/llvm-strip" NM="$TC/bin/llvm-nm"
  export CFLAGS="-O2 -fPIC" CPPFLAGS="-I$P/include" LDFLAGS="-L$P/lib"
  export PKG_CONFIG_LIBDIR="$P/lib/pkgconfig" PKG_CONFIG_PATH="$P/lib/pkgconfig"
  local CONF=(--host="$HOST" --prefix="$P" --enable-static --disable-shared)

  echo "::group::freetype $ABI"
  tar -xf "$SRC/freetype.tar.xz" -C "$B"
  (cd "$B/freetype-$FREETYPE_V" && ./configure "${CONF[@]}" --with-zlib=no --with-bzip2=no --with-png=no \
     --with-harfbuzz=no --with-brotli=no && make -j"$JOBS" && make install)
  echo "::endgroup::"

  echo "::group::fribidi $ABI"
  tar -xf "$SRC/fribidi.tar.xz" -C "$B"
  (cd "$B/fribidi-$FRIBIDI_V" && ./configure "${CONF[@]}" --disable-docs && make -j"$JOBS" && make install)
  echo "::endgroup::"

  echo "::group::libass $ABI"
  tar -xf "$SRC/libass.tar.xz" -C "$B"
  (cd "$B/libass-$LIBASS_V" && ./configure "${CONF[@]}" --disable-fontconfig --disable-require-system-font-provider \
     --disable-harfbuzz --disable-asm && make -j"$JOBS" && make install)
  echo "::endgroup::"

  echo "::group::lame $ABI"
  tar -xf "$SRC/lame.tar.gz" -C "$B"
  (cd "$B/lame-$LAME_V" && ./configure "${CONF[@]}" --disable-frontend --disable-decoder && make -j"$JOBS" && make install)
  echo "::endgroup::"

  echo "::group::x264 $ABI"
  tar -xf "$SRC/x264.tar.bz2" -C "$B"
  (cd "$B/x264-stable" && ./configure --host="$HOST" --cross-prefix="$TC/bin/llvm-" --prefix="$P" \
     --enable-static --enable-pic --disable-cli "${ASM_FLAGS[@]}" && make -j"$JOBS" && make install)
  echo "::endgroup::"

  echo "::group::ffmpeg $ABI"
  tar -xf "$SRC/ffmpeg.tar.xz" -C "$B"
  (cd "$B/ffmpeg-$FFMPEG_V" && ./configure --prefix="$P" --target-os=android --arch="$ARCH" --cpu="$CPU" \
     --enable-cross-compile --cc="$CC" --cxx="$CXX" --ar="$AR" --ranlib="$RANLIB" --strip="$STRIP" --nm="$NM" \
     --sysroot="$TC/sysroot" --pkg-config=pkg-config --pkg-config-flags=--static \
     --extra-cflags="-I$P/include" --extra-ldflags="-L$P/lib" --extra-libs="-lm" \
     --enable-gpl --enable-version3 --enable-libx264 --enable-libmp3lame \
     --enable-libass --enable-libfreetype --enable-libfribidi \
     --enable-static --disable-shared --enable-pic --disable-doc --disable-ffplay --disable-debug \
     --disable-indevs --enable-indev=lavfi --disable-outdevs --disable-vulkan "${ASM_FLAGS[@]}" \
     && make -j"$JOBS" && make install)
  echo "::endgroup::"

  echo "::group::quickjs $ABI"
  tar -xf "$SRC/quickjs.tar.gz" -C "$B"
  cmake -S "$B/quickjs-$QJS_V" -B "$B/qjs-build" -DCMAKE_BUILD_TYPE=Release \
    -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" -DANDROID_ABI="$ABI" \
    -DANDROID_PLATFORM="android-$API" -DBUILD_SHARED_LIBS=OFF
  cmake --build "$B/qjs-build" --target qjs_exe -j"$JOBS" || cmake --build "$B/qjs-build" -j"$JOBS"
  echo "::endgroup::"

  local OUT="$ROOT/android/app/src/main/jniLibs/$ABI"
  mkdir -p "$OUT"
  "$STRIP" -o "$OUT/libffmpeg.so" "$P/bin/ffmpeg"
  "$STRIP" -o "$OUT/libffprobe.so" "$P/bin/ffprobe"
  "$STRIP" -o "$OUT/libqjs.so" "$(find "$B/qjs-build" -maxdepth 1 -type f -name qjs -perm -u+x | head -1)"
  ls -la "$OUT"
  file "$OUT"/* 2>/dev/null || true
}

for abi in "${@:-arm64-v8a}"; do build_abi "$abi"; done
