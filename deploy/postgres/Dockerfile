# PostgreSQL 16 + pgvector (semantic search) + PostGIS 3 (radius / map-bounds search).
# One instance locally, but every service gets its own database and login (see init/).
# Based on the pgvector image (Debian bookworm) because the PostGIS images for PG16 are on
# Debian bullseye, which the PostgreSQL apt repository no longer serves.
FROM pgvector/pgvector:0.8.7-pg16-bookworm

RUN apt-get update \
 && apt-get install -y --no-install-recommends postgresql-16-postgis-3 postgresql-16-postgis-3-scripts \
 && rm -rf /var/lib/apt/lists/*

# Runs only on an empty data volume.
COPY init/ /docker-entrypoint-initdb.d/
