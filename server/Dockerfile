# server/Dockerfile — sahur-server for a NAS (docs serie-4.x/28 §6).
#
# Built by the release workflow from binaries compiled outside it, one per architecture under
# dist/<TARGETARCH>/ (amd64, arm64, arm): QEMU compiling Rust is many times slower than building on
# the matching runner. The base is the runners' own Ubuntu, so the binaries' glibc is there.
#
#   docker run -d -p 8484:8484 -v sahur:/data ghcr.io/xxyzaxis/sahur-server
#   then open it from the home network: the first visit creates the account (name and password)

FROM ubuntu:24.04
ARG TARGETARCH
RUN apt-get update \
 && apt-get install -y --no-install-recommends ca-certificates \
 && rm -rf /var/lib/apt/lists/* \
 && useradd --system --uid 10001 --home-dir /data sahur \
 && mkdir -p /data /web \
 && chown sahur /data
COPY dist/${TARGETARCH}/sahur-server /usr/local/bin/sahur-server
COPY dist/web/ /web/
# 0.0.0.0 inside the container: what reaches it is decided by the port mapping (docs 28 §5).
ENV SAHUR_BIND=0.0.0.0:8484 \
    SAHUR_DATA_DIR=/data \
    SAHUR_WEB_ROOT=/web
VOLUME ["/data"]
EXPOSE 8484
USER sahur
ENTRYPOINT ["/usr/local/bin/sahur-server"]
