import { describe, expect, it } from "vitest";
import { adSchema, adToValues, emptyAdValues, nextView, rejectFile, suggestTitle, valuesToInput, type AdFormValues } from "./ad-form";
import type { OwnerAd } from "./types";

const valid: AdFormValues = {
  ...emptyAdValues({ country: "LK", city: "Colombo" }),
  categoryId: "1", brandId: "1", modelId: "1", manufactureYear: "2017", mileageKm: "62000",
  title: "2017 Toyota Aqua G", price: "6750000",
};

const errorsOf = (values: AdFormValues) => {
  const result = adSchema.safeParse(values);
  return result.success ? {} : Object.fromEntries(result.error.issues.map((issue) => [issue.path.join("."), issue.message]));
};

describe("adSchema", () => {
  it("accepts a complete ad", () => {
    expect(adSchema.safeParse(valid).success).toBe(true);
  });

  it("requires the vehicle basics with friendly messages", () => {
    const errors = errorsOf({ ...valid, brandId: "", manufactureYear: "", price: "0" });
    expect(errors.brandId).toBe("Choose a make");
    expect(errors.manufactureYear).toBe("Enter the year of manufacture");
    expect(errors.price).toBe("Enter the price as a whole number");
  });

  it("rejects malformed optional numbers but allows them empty", () => {
    expect(errorsOf({ ...valid, engineCc: "12abc" }).engineCc).toBeDefined();
    expect(errorsOf({ ...valid, engineCc: "" }).engineCc).toBeUndefined();
  });

  it("checks fields against each other", () => {
    expect(errorsOf({ ...valid, registrationYear: "2015" }).registrationYear).toMatch(/Check the years/);
    expect(errorsOf({ ...valid, showPhone: true, contactPhone: "" }).contactPhone).toBeDefined();
    expect(errorsOf({ ...valid, mileageKm: "" }).mileageKm).toMatch(/mileage/);
    expect(errorsOf({ ...valid, condition: "BRAND_NEW", mileageKm: "" }).mileageKm).toBeUndefined();
  });
});

describe("conversions", () => {
  it("turns form strings into the API payload, dropping empty optionals", () => {
    const input = valuesToInput({ ...valid, bodyTypeId: "", fuelType: "HYBRID", color: "  " });
    expect(input).toMatchObject({ categoryId: 1, manufactureYear: 2017, mileageKm: 62000, price: 6750000, fuelType: "HYBRID", currency: "LKR" });
    expect(input.bodyTypeId).toBeUndefined();
    expect(input.color).toBeUndefined();
    expect(input.registrationYear).toBeUndefined();
  });

  it("loads an existing ad back into the form", () => {
    const ad = {
      title: "2017 Toyota Aqua G", description: null, price: 6750000, currency: "LKR", negotiable: false, country: "LK",
      city: "Kandy", contactPhone: null, showPhone: false,
      vehicle: {
        categoryId: 1, brandId: 1, modelId: 1, bodyTypeId: null, manufactureYear: 2017, registrationYear: 2018, mileageKm: 62000,
        fuelType: "HYBRID", transmission: null, condition: "USED", engineCc: 1500, color: null,
        features: [{ value: "AIR_CONDITIONING", label: "Air conditioning" }],
      },
    } as unknown as OwnerAd;
    expect(adToValues(ad)).toMatchObject({
      brandId: "1", bodyTypeId: "", registrationYear: "2018", fuelType: "HYBRID", transmission: "", engineCc: "1500",
      features: ["AIR_CONDITIONING"], price: "6750000", city: "Kandy", description: "",
    });
  });

  it("suggests a title from the chosen vehicle", () => {
    expect(suggestTitle("2017", "Toyota", "Aqua")).toBe("2017 Toyota Aqua");
    expect(suggestTitle("", "Toyota")).toBe("Toyota");
  });
});

describe("photos", () => {
  it("labels new uploads with the next missing view", () => {
    expect(nextView([])).toBe("FRONT_ANGLE");
    expect(nextView(["FRONT_ANGLE"])).toBe("REAR_ANGLE");
  });

  it("rejects unsupported or oversized files", () => {
    expect(rejectFile({ type: "image/gif", size: 1000 })).toMatch(/JPEG/);
    expect(rejectFile({ type: "image/jpeg", size: 11 * 1024 * 1024 })).toMatch(/10 MB/);
    expect(rejectFile({ type: "image/webp", size: 1000 })).toBeNull();
  });
});
