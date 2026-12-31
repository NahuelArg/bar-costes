#!/bin/bash
# Arranca PostgreSQL (vacío, solo accesible desde dentro del contenedor) y después la app.
# Flyway crea las tablas y DatosDemo mete los datos inventados.
set -euo pipefail

datos=/tmp/demo-postgres
rm -rf "$datos"   # datos de un arranque anterior del mismo contenedor
initdb --pgdata="$datos" --username=postgres --auth=trust --encoding=UTF8 --locale=C.UTF-8 >/dev/null

# fsync=off: más rápido, y da igual perder datos que se regeneran en cada arranque.
postgres -D "$datos" -c listen_addresses=localhost -c port=5432 -c unix_socket_directories=/tmp \
  -c shared_buffers=16MB -c max_connections=20 -c fsync=off &
until pg_isready -q -h localhost; do sleep 0.2; done
createdb -h localhost bar_costes_demo

java -jar /app/app.jar &

# Si uno de los dos se para, se para el contenedor entero y Render lo reinicia limpio.
trap 'kill $(jobs -p) 2>/dev/null' TERM INT EXIT
wait -n
