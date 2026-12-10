# syntax=docker/dockerfile:1
# The AppView, as CI publishes it (`.github/workflows/appview-image.yml`) and `docker compose --profile appview` runs it locally.
# Both stages are Eclipse Temurin 25 on Ubuntu, pinned by digest; bump them together, deliberately.
FROM eclipse-temurin:25-jdk@sha256:eb239215d8ac266fa3bee3a79b24274dcfb53ce7e762d24d2147685435b1aaec AS build
WORKDIR /src
COPY . .
# The Gradle user home (wrapper distribution, dependencies, build cache) is a BuildKit cache mount, kept by the builder between
# builds and never part of the image.
RUN --mount=type=cache,target=/root/.gradle ./gradlew :server-appview:installDist --no-daemon -q

FROM eclipse-temurin:25-jre@sha256:9d77fb5aea608a432ba5d27f56955e785b8f7f2f646672f702d1c662d4de556c
# A system user, so a compromise of the process isn't root in the container. Nothing under /app is writable: the AppView keeps its
# state in Postgres and its scratch files (repo reindex CARs) in the JVM's temp dir.
RUN groupadd --system appview && useradd --system --gid appview --no-create-home --shell /usr/sbin/nologin appview
COPY --from=build /src/server/appview/build/install/server-appview /app
USER appview
# The start script passes JAVA_OPTS to the JVM. The heap follows the container's memory limit, an OutOfMemoryError ends the process
# so the orchestrator restarts it rather than leaving it half alive, and logs are JSON lines (logback-json.xml) for a log collector.
# Override JAVA_OPTS to change any of it; logback.xml (plain text) is the default outside this image.
ENV APPVIEW_PORT=8081 \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError -Dlogback.configurationFile=logback-json.xml"
EXPOSE 8081
# /xrpc/_ready answers 200 while the database answers. The image has no curl or wget, so bash's /dev/tcp sends the request.
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
    CMD ["bash", "-c", "exec 3<>/dev/tcp/127.0.0.1/${APPVIEW_PORT} && printf 'GET /xrpc/_ready HTTP/1.0\\r\\nHost: localhost\\r\\n\\r\\n' >&3 && head -n 1 <&3 | grep -q ' 200 '"]
ENTRYPOINT ["/app/bin/server-appview"]
