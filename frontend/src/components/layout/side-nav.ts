/**
 * The side navigation of the signed-in areas (account, selling, admin): a row of tabs on
 * phones, a ruled list with an orange marker on the current page from md up.
 */
export const SIDE_NAV = "-mx-4 flex overflow-x-auto border-b px-4 md:mx-0 md:flex-col md:overflow-visible md:border-b-0 md:border-l md:px-0";

export const SIDE_LINK =
  "flex shrink-0 items-center gap-2.5 border-b-2 border-transparent px-3.5 py-2.5 text-sm font-medium text-muted-foreground transition-colors hover:text-foreground md:-ml-px md:border-b-0 md:border-l-2 aria-[current=page]:border-primary aria-[current=page]:text-foreground [&_svg]:size-4";

/** The area's name above its navigation. */
export const AREA_GRID = "grid gap-8 pt-8 pb-16 md:grid-cols-[220px_minmax(0,1fr)] md:gap-12 md:pt-12";
