# syntax=docker/dockerfile:1
# The atproto PDS with Spaces (the Spaces beta), patched for the local stack.
#
# Image: ghcr.io/bluesky-social/pds 0.4.600, built 2026-11-30 from bluesky-social/pds f3ce8887 on @atproto/pds 0.6.0, the first
# release with spaces in atproto main (bluesky-social/atproto#6031). It's the ordinary PDS distribution, so its CHANGELOG
# (packages/pds/CHANGELOG.md) is where spaces changes are announced now; there are no alpha migration guides any more. Multi-arch
# (amd64 and arm64), Alpine, runs as root from /app, with @atproto/pds at /app/node_modules/@atproto/pds and every package under
# /app/node_modules/.pnpm. Its databases don't migrate from the Spaces alpha's (upstream squashed those migrations), so a stack
# made under the alpha image needs `scripts/dev.sh --reset`. Pinned by digest; bump deliberately and re-run
# docker/scripts/spaces-smoke.sh and syncer-smoke.sh.
#
# The OAuth sign-in page sets its CSRF cookie with `Secure` and its JS echoes the cookie back as a
# header. The local PDS serves plain http://localhost:2583: Chrome treats localhost as a secure
# context and keeps the cookie, but WebKit (iOS's ASWebAuthenticationSession) drops it, so iOS
# sign-in fails with "Missing CSRF header". The patch makes only that cookie non-Secure; the session
# cookies were never Secure. Upstream notes the CSRF cookie is redundant with SameSite sessions.
# The find must match exactly one file, and the grep fails the build if the line has drifted.

FROM ghcr.io/bluesky-social/pds:0.4.600@sha256:56a265473c54e76aa69902f73a6ec6eb44d90b49a40526a725bcf69ec3e22f93
# The one pipe counts the find's lines inside a substitution, whose status the test after it doesn't use.
# hadolint ignore=DL4006
RUN set -e; \
    f=$(find /app -path '*/oauth-provider/dist/router/assets/csrf.js'); \
    if [ "$(printf '%s' "$f" | grep -c .)" -ne 1 ]; then echo "expected exactly one oauth-provider csrf.js, found: '$f'" >&2; exit 1; fi; \
    sed -i 's/^    secure: true,$/    secure: false, \/\/ local stack: WebKit drops Secure cookies on http:\/\/localhost/' "$f"; \
    grep -q 'secure: false, // local stack' "$f"
# PDS_DATA_DIRECTORY, so a new named volume starts from an existing directory.
RUN mkdir -p /pds
