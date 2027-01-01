# syntax=docker/dockerfile:1
# The web app's production build and the server it goes out from (dev/web-hosting), as CI tests it in a browser. Gradle builds the site
# first, for one AppView, whose address is compiled in; this image only packs it:
#   ./gradlew :webApp:wasmJsBrowserDistribution -Pactivitytracker.productionHost=<host>
#   docker build -f docker/web.Dockerfile --build-context site=webApp/build/dist/wasmJs/productionExecutable -t activity-tracker-web .
# Both stages are Caddy 2.11 on Alpine, pinned by digest; bump them together, deliberately.
FROM caddy:2-alpine@sha256:003a97808e781aa9f7e75cc2f43d34d461099031faf5e20faefb9f61126836f0 AS packed
RUN apk add --no-cache brotli
# `site` is the build context named on the command line, which Hadolint can't see.
# hadolint ignore=DL3022
COPY --from=site / /srv
# A site built without an https AppView calls localhost, which no athlete has.
RUN grep -q '<meta property="og:image" content="https://' /srv/index.html \
    || { echo "This site was built for the local stack: set activitytracker.productionHost" >&2; exit 1; }
# Compressed once here, since the app is tens of megabytes of WebAssembly: the server sends these files as they are.
RUN find /srv -type f \( -name '*.js' -o -name '*.wasm' -o -name '*.html' -o -name '*.cvr' -o -name '*.ttf' -o -name '*.svg' \) \
    -exec brotli --quality=11 --keep {} + -exec gzip -9 -k {} +

FROM caddy:2-alpine@sha256:003a97808e781aa9f7e75cc2f43d34d461099031faf5e20faefb9f61126836f0
COPY deploy/web/Caddyfile /etc/caddy/Caddyfile
COPY --from=packed /srv /srv
# Nothing it serves or runs needs root.
USER nobody
ENV PORT=8080
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s CMD ["wget", "-q", "--spider", "http://127.0.0.1:8080/"]
