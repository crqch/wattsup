# syntax=docker/dockerfile:1
# WATTS up global counter: zero runtime dependencies; Bun executes TypeScript directly.
FROM oven/bun:1

WORKDIR /app

COPY package.json tsconfig.json ./
COPY src ./src

# The database lives in a mounted volume so totals survive container upgrades.
RUN mkdir -p /data && chown -R bun:bun /data /app
USER bun

ENV HOST=0.0.0.0 \
    PORT=8787 \
    DATA_DIR=/data

VOLUME ["/data"]
EXPOSE 8787

HEALTHCHECK --interval=30s --timeout=3s --start-period=5s --retries=3 \
    CMD bun -e "const r = await fetch('http://127.0.0.1:' + (process.env.PORT || 8787) + '/api/v1/health'); process.exit(r.ok ? 0 : 1)"

CMD ["bun", "src/index.ts"]
