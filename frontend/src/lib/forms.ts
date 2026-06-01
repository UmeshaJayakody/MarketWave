import type { FieldValues, Path, UseFormSetError } from "react-hook-form";
import { errorMessage, isApiError } from "@/lib/api/problem";

/**
 * Puts server-side validation errors on the matching form fields and returns a message
 * for everything that is not tied to a field.
 */
export function applyServerErrors<T extends FieldValues>(error: unknown, setError: UseFormSetError<T>, fields: readonly Path<T>[]): string | null {
  if (isApiError(error)) {
    const fieldErrors = error.fieldErrors;
    let matched = false;
    for (const field of fields) {
      const message = fieldErrors[field];
      if (message) {
        setError(field, { message });
        matched = true;
      }
    }
    if (matched && error.code === "VALIDATION_FAILED") return null;
  }
  return errorMessage(error);
}
