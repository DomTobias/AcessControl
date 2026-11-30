# Ambiente de build do PJSIP para Android (reprodutível).
FROM ubuntu:24.04
ENV DEBIAN_FRONTEND=noninteractive
RUN apt-get update && apt-get install -y --no-install-recommends \
      build-essential swig openjdk-17-jdk-headless curl unzip ca-certificates python3 file \
    && rm -rf /var/lib/apt/lists/*
ARG NDK_VERSION=r27c
RUN curl -fsSL -o /tmp/ndk.zip https://dl.google.com/android/repository/android-ndk-${NDK_VERSION}-linux.zip \
    && unzip -q /tmp/ndk.zip -d /opt && rm /tmp/ndk.zip
ENV ANDROID_NDK_ROOT=/opt/android-ndk-${NDK_VERSION}
ARG PJSIP_VERSION=2.15.1
RUN curl -fsSL -o /tmp/pj.tgz https://github.com/pjsip/pjproject/archive/refs/tags/${PJSIP_VERSION}.tar.gz \
    && mkdir -p /src && tar -xzf /tmp/pj.tgz -C /src && mv /src/pjproject-${PJSIP_VERSION} /src/pjproject && rm /tmp/pj.tgz
ENV PJSIP_VERSION=${PJSIP_VERSION} NDK_VERSION=${NDK_VERSION}
COPY config_site.h /src/pjproject/pjlib/include/pj/config_site.h
COPY build.sh /build.sh
RUN chmod +x /build.sh
CMD ["/build.sh"]
