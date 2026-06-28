import { render } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { Markdown } from "./markdown";

describe("Markdown", () => {
  it("renders paragraphs, headings, lists and bold", () => {
    const { container } = render(<Markdown text={"## Why us\n\nWe **inspect** every car.\nCall us.\n\n- Leasing\n- Trade-ins"} />);
    expect(container.querySelector("h2")?.textContent).toBe("Why us");
    expect(container.querySelector("strong")?.textContent).toBe("inspect");
    expect(container.querySelectorAll("li")).toHaveLength(2);
    expect(container.querySelector("p br")).not.toBeNull();
  });

  it("never turns text into markup", () => {
    const { container } = render(<Markdown text={'<img src=x onerror="alert(1)"> <script>alert(1)</script>'} />);
    expect(container.querySelector("img")).toBeNull();
    expect(container.querySelector("script")).toBeNull();
    expect(container.textContent).toContain("<script>");
  });
});
