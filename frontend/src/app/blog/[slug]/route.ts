/** Old "/blog/{slug}" links: the same article at /guides/{slug}. */
export async function GET(request: Request, { params }: RouteContext<"/blog/[slug]">) {
  const { slug } = await params;
  return Response.redirect(new URL(`/guides/${encodeURIComponent(slug)}`, request.url), 308);
}
