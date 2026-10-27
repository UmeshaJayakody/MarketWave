/** The marketplace's old "/blog" address: Reviews & guides live at /guides. Dealer blogs are untouched (their hosts are rewritten to /sites first). */
export function GET(request: Request) {
  return Response.redirect(new URL("/guides", request.url), 308);
}
