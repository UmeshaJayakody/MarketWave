# PostgreSQL 16 + PostGIS 3.5 (radius / map-bounds search) + pgvector (semantic search).
# One instance locally, but every service gets its own database and login (see init/).
FROM postgis/postgis:16-3.5

RUN apt-get update \
 && apt-get install -y --no-install-recommends postgresql-16-pgvector \
 && rm -rf /var/lib/apt/lists/*

# Runs after the PostGIS image's own init script (alphabetical order), only on an empty volume.
COPY init/ /docker-entrypoint-initdb.d/
