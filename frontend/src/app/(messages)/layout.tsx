import { SiteHeader } from "@/components/layout/site-header";
import { SkipLink } from "@/components/layout/skip-link";

/**
 * Messages fill the window under the header, like a messaging app: no footer to scroll past,
 * and the conversation and its composer always in view.
 */
export default function MessagesAreaLayout({ children }: LayoutProps<"/">) {
  return (
    <>
      <SkipLink />
      <SiteHeader />
      <main id="main" tabIndex={-1} className="flex min-h-0 flex-1 flex-col outline-none">{children}</main>
    </>
  );
}
