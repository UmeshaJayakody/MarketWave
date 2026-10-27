import { BlogManager } from "@/components/sites/blog-manager";

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function StoreBlogPage() {
  return <BlogManager />;
}
