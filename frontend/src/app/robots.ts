import type { MetadataRoute } from "next";

/** The marketplace's robots.txt. Dealer sites serve their own (app/sites/[site]/robots.txt). */
export default function robots(): MetadataRoute.Robots {
  return {
    rules: { userAgent: "*", allow: "/", disallow: ["/account", "/seller", "/sell", "/admin", "/editor", "/sites/", "/api/"] },
  };
}
