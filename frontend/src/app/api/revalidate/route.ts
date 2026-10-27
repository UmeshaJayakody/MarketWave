import { revalidateTag } from "next/cache";
import { timingSafeEqual } from "node:crypto";

/**
 * On-demand revalidation, called by site-service after a dealer publishes (or changes their
 * profile or blog) and after staff publish or change a Reviews & guides article: expires the
 * given cache tags so the next visitor gets the new version. Only site:{handle} and guides
 * tags are accepted, and only with the shared secret.
 */
const SECRET = process.env.REVALIDATE_SECRET ?? (process.env.NODE_ENV === "production" ? undefined : "dev-revalidate-secret");
const TAG = /^(site:[a-z0-9-]{3,40}|guides)$/;

function authorized(provided: string | null): boolean {
  if (!SECRET || !provided) return false;
  const a = Buffer.from(provided);
  const b = Buffer.from(SECRET);
  return a.length === b.length && timingSafeEqual(a, b);
}

export async function POST(request: Request) {
  if (!authorized(request.headers.get("x-revalidate-secret"))) {
    return Response.json({ error: "unauthorized" }, { status: 401 });
  }
  const body = (await request.json().catch(() => null)) as { tags?: unknown } | null;
  const tags = Array.isArray(body?.tags) ? body.tags.filter((tag): tag is string => typeof tag === "string" && TAG.test(tag)) : [];
  if (tags.length === 0) return Response.json({ error: "no valid tags" }, { status: 400 });
  for (const tag of tags) revalidateTag(tag, { expire: 0 });
  return Response.json({ revalidated: tags });
}
