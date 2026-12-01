FROM alpine:3.20
# v0.40.6: ultima version estable (2026-10-23) al escribir esto.
ARG PB_VERSION=0.40.6
ARG TARGETARCH
RUN apk add --no-cache ca-certificates unzip wget \
 && wget -qO /tmp/pb.zip "https://github.com/pocketbase/pocketbase/releases/download/v${PB_VERSION}/pocketbase_${PB_VERSION}_linux_${TARGETARCH:-amd64}.zip" \
 && unzip /tmp/pb.zip pocketbase -d /pb && rm /tmp/pb.zip
WORKDIR /pb
EXPOSE 8090
# El superusuario sale de PB_ADMIN_EMAIL / PB_ADMIN_PASSWORD en cada arranque.
CMD ["sh", "-c", "[ -n \"$PB_ADMIN_PASSWORD\" ] && [ \"$PB_ADMIN_PASSWORD\" != cambia-esta-clave ] || { echo 'ERROR: define PB_ADMIN_PASSWORD en .env (no vacia ni la de .env.example)' >&2; exit 1; }; /pb/pocketbase superuser upsert \"$PB_ADMIN_EMAIL\" \"$PB_ADMIN_PASSWORD\" && exec /pb/pocketbase serve --http=0.0.0.0:8090"]
