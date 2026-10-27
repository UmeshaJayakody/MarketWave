import { describe, expect, it } from "vitest";
import { ApiError, errorMessage } from "./problem";

describe("errorMessage", () => {
  it("explains the gateway's rate limit, which says nothing itself", () => {
    expect(errorMessage(new ApiError({ status: 429, title: "Too Many Requests" }))).toBe("Too many attempts. Wait a minute and try again.");
  });

  it("keeps a service's own explanation", () => {
    expect(errorMessage(new ApiError({ status: 429, detail: "You have contacted a lot of sellers today." })))
      .toBe("You have contacted a lot of sellers today.");
    expect(errorMessage(new ApiError({ status: 401, detail: "Email or password is incorrect" }))).toBe("Email or password is incorrect");
  });
});
