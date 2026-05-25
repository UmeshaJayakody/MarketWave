# 0010. S3 API for media, RustFS locally

- Status: Accepted
- Date: 2026-05-22

## Context

Vehicle and store media should not flow through the services: large uploads tie up threads and bandwidth. MinIO no
longer publishes community Docker images, so the original local setup needed a replacement.

## Decision

Browsers upload directly to object storage with short-lived presigned URLs issued by the owning service; services
store object keys and serve media through the storage endpoint or a CDN. All code uses the AWS S3 SDK against a
configurable endpoint: RustFS locally, and AWS S3, Cloudflare R2 or OCI Object Storage in production.

## Consequences

- Services handle only small JSON requests; uploads scale with the storage provider.
- Uploaded objects must be validated after upload (size, type) before an ad can be published.
- Switching providers is configuration only.
