#!/usr/bin/env bash
# Compila libpjsua2.so por ABI e gera as classes Java (SWIG). Saída em /out.
set -euo pipefail
ABIS="${ABIS:-arm64-v8a armeabi-v7a x86_64}"
API="${APP_PLATFORM:-android-29}"
cd /src/pjproject
mkdir -p /out/jniLibs /out/java
for abi in $ABIS; do
  echo "=== PJSIP $abi ($API)"
  make distclean >/dev/null 2>&1 || true
  TARGET_ABI=$abi APP_PLATFORM=$API ./configure-android --use-ndk-cflags \
    --disable-ssl --disable-libsrtp --disable-speex-aec --disable-speex-codec \
    --disable-gsm-codec --disable-ilbc-codec --disable-l16-codec --disable-g722-codec \
    --disable-g7221-codec --disable-opencore-amr --disable-silk --disable-opus \
    --disable-bcg729 --disable-ffmpeg --disable-openh264 --disable-v4l2 --disable-sdl \
    --disable-libwebrtc --disable-libwebrtc-aec3 --disable-darwin-ssl --disable-upnp
  make dep >/dev/null && make -j"$(nproc)" >/dev/null
  # Só a variante Java (o Makefile raiz do SWIG também gera uma libpjsua2.so de C#/Xamarin, sem JNI).
  ( cd pjsip-apps/src/swig/java && make clean >/dev/null 2>&1 || true; TARGET_ABI=$abi make >/dev/null )
  mkdir -p /out/jniLibs/$abi
  cp pjsip-apps/src/swig/java/android/pjsua2/src/main/jniLibs/$abi/libpjsua2.so /out/jniLibs/$abi/
  NM="$ANDROID_NDK_ROOT"/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-nm
  [ "$($NM -D /out/jniLibs/$abi/libpjsua2.so | grep -c Java_org_pjsip)" -gt 100 ] || { echo "ERRO: libpjsua2.so sem símbolos JNI"; exit 1; }
  "$ANDROID_NDK_ROOT"/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip --strip-unneeded /out/jniLibs/$abi/libpjsua2.so
  cp "$ANDROID_NDK_ROOT"/toolchains/llvm/prebuilt/linux-x86_64/sysroot/usr/lib/$( \
      case $abi in arm64-v8a) echo aarch64-linux-android;; armeabi-v7a) echo arm-linux-androideabi;; x86_64) echo x86_64-linux-android;; esac \
    )/libc++_shared.so /out/jniLibs/$abi/
done
JAVA_SRC=$(dirname "$(find pjsip-apps/src/swig -path '*org/pjsip/pjsua2/Endpoint.java' | head -1)")
JAVA_ROOT="${JAVA_SRC%/org/pjsip/pjsua2}"
cp -r "$JAVA_ROOT/org" /out/java/
echo "pjproject ${PJSIP_VERSION:-?} · NDK ${NDK_VERSION:-?} · ABIs: $ABIS · $(date -u +%F)" > /out/BUILD_INFO.txt
ls -la /out/jniLibs/*
