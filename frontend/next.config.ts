import type { NextConfig } from "next";

const ROOT_DOMAIN = process.env.NEXT_PUBLIC_ROOT_DOMAIN ?? "localhost:3000";
const SECURE = !ROOT_DOMAIN.startsWith("localhost");
const DEV = process.env.NODE_ENV !== "production";
const origin = (url: string) => {
  try {
    return new URL(url).origin;
  } catch {
    return url;
  }
};
const API = origin(process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080");
/** Where photos are served from and uploaded to (object storage), space-separated. */
const MEDIA = (process.env.NEXT_PUBLIC_MEDIA_ORIGINS ?? "http://localhost:9000").split(/[\s,]+/).filter(Boolean).join(" ");
const STORAGE = "https://*.amazonaws.com https://*.r2.cloudflarestorage.com";
const GOOGLE = "https://accounts.google.com";

/**
 * What a page may load and from where. Scripts: the app's own (Next.js needs inline ones), and
 * Google sign-in. Connections: the API and its WebSocket, object storage (photo uploads go
 * straight there), map tiles, Google. Frames: OpenStreetMap on dealer sites' contact blocks,
 * Google sign-in. Forms post here or to PayHere's checkout. Nobody else may frame the site.
 */
const CONTENT_SECURITY_POLICY = [
  "default-src 'self'",
  `script-src 'self' 'unsafe-inline'${DEV ? " 'unsafe-eval'" : ""} ${GOOGLE}`,
  `style-src 'self' 'unsafe-inline' ${GOOGLE}`,
  `img-src 'self' data: blob: https: ${MEDIA}`,
  "font-src 'self' data:",
  `connect-src 'self' ${API} ${API.replace(/^http/, "ws")} ${MEDIA} ${STORAGE} https://tile.openstreetmap.org ${GOOGLE}${DEV ? " ws:" : ""}`,
  "worker-src 'self' blob:",
  `frame-src https://www.openstreetmap.org ${GOOGLE}`,
  "frame-ancestors 'self'",
  "form-action 'self' https://sandbox.payhere.lk https://www.payhere.lk",
  "base-uri 'self'",
  "object-src 'none'",
  ...(SECURE ? ["upgrade-insecure-requests"] : []),
].join("; ");

const SECURITY_HEADERS = [
  { key: "Content-Security-Policy", value: CONTENT_SECURITY_POLICY },
  { key: "X-Content-Type-Options", value: "nosniff" },
  { key: "X-Frame-Options", value: "SAMEORIGIN" },
  { key: "Referrer-Policy", value: "strict-origin-when-cross-origin" },
  // "Near me" in the finders; nothing else.
  { key: "Permissions-Policy", value: "geolocation=(self), camera=(), microphone=(), payment=(), usb=()" },
  ...(SECURE ? [{ key: "Strict-Transport-Security", value: "max-age=63072000; includeSubDomains" }] : []),
];

// The station finder became two, EV charging and service and wash (/stations is now the page
// between them): an old finder address goes to the finder it was asking for, query kept.
const OLD_STATION_FINDER = ["type", "q", "near", "lat", "open", "offers", "sort", "view", "page"];

const nextConfig: NextConfig = {
  async headers() {
    return [{ source: "/:path*", headers: SECURITY_HEADERS }];
  },
  async redirects() {
    return [
      { source: "/stations", has: [{ type: "query", key: "type", value: "charging|CHARGING" }], destination: "/stations/ev-charging", permanent: true },
      { source: "/stations", has: [{ type: "query", key: "connector" }], destination: "/stations/ev-charging", permanent: true },
      ...OLD_STATION_FINDER.map((key) => ({
        source: "/stations", has: [{ type: "query" as const, key }], destination: "/stations/service", permanent: true,
      })),
    ];
  },
  // Self-contained server bundle for the Docker image (the Dockerfile sets NEXT_OUTPUT); a local
  // production run (`npm run preview`) uses next start, which doesn't serve that bundle.
  output: process.env.NEXT_OUTPUT === "standalone" ? "standalone" : undefined,
  poweredByHeader: false,
  cacheComponents: true,
  partialPrefetching: true,
  images: {
    formats: ["image/avif", "image/webp"],
    // Vehicle and store media served from S3-compatible object storage.
    remotePatterns: [
      { protocol: "http", hostname: "localhost", port: "9000" },
      { protocol: "https", hostname: "**.amazonaws.com" },
      { protocol: "https", hostname: "**.r2.cloudflarestorage.com" },
    ],
  },
  experimental: {
    // Next.js's upgrade notices for coding agents: security upgrades only.
    agentUpgrade: "security",
  },
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
        as: "*.css",
      },
    },
  },
};

export default nextConfig;
