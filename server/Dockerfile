FROM alpine:3.24@sha256:f59abe656b692d901e184be3445e084786602108599d2a51d229c0f5a48c71bf
ARG TARGETARCH
RUN apk add --no-cache ca-certificates unzip wget \
 && case "${TARGETARCH:-amd64}" in \
      amd64) sha=ee919171755ee3fadec1dbf127010263157b6390fb4b1158902a5b1d8a816156 ;; \
      arm64) sha=81c07246885c3f257f6b325b65fb9658341e576bbb638cc0eedc1059849a169b ;; \
      *) echo "Arquitectura de PocketBase no soportada" >&2; exit 1 ;; \
    esac \
 && wget -qO /tmp/pb.zip "https://ganigeorgiev.com/meta/pocketbase/pocketbase/download/v0.43.0/pocketbase_0.43.0_linux_${TARGETARCH:-amd64}.zip" \
 && echo "$sha  /tmp/pb.zip" | sha256sum -c - \
 && unzip /tmp/pb.zip pocketbase -d /pb && rm /tmp/pb.zip
WORKDIR /pb
EXPOSE 8090
# El superusuario sale de PB_ADMIN_EMAIL / PB_ADMIN_PASSWORD en cada arranque.
CMD ["sh", "-c", "[ -n \"$PB_ADMIN_PASSWORD\" ] && [ \"$PB_ADMIN_PASSWORD\" != cambia-esta-clave ] || { echo 'ERROR: define PB_ADMIN_PASSWORD en .env (no vacia ni la de .env.example)' >&2; exit 1; }; /pb/pocketbase superuser upsert \"$PB_ADMIN_EMAIL\" \"$PB_ADMIN_PASSWORD\" && exec /pb/pocketbase serve --http=0.0.0.0:8090"]
