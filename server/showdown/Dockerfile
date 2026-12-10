FROM node:22-bookworm-slim@sha256:bb1bfa8eeb0ecbb463fc52f1b689d147b73f53cc57ab6cf0d22eb27504e27070
ARG SHOWDOWN_REVISION=24c80eefdadc02bbcac1d3a3e69c9f89dad244f7
RUN apt-get update && apt-get install -y --no-install-recommends git ca-certificates \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /opt/showdown
RUN git init && git fetch --depth=1 https://github.com/smogon/pokemon-showdown.git "$SHOWDOWN_REVISION" \
    && git checkout --detach FETCH_HEAD && npm ci && node build \
    && cp config/config-example.js config/config.js && chown -R node:node /opt/showdown
COPY --chown=node:node tournament-engine.cjs ./
USER node
EXPOSE 8000
CMD ["node", "pokemon-showdown", "start", "--skip-build", "8000"]
