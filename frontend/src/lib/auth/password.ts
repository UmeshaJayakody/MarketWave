/** Client-side mirror of identity-service's PasswordPolicy, for instant feedback (the server still decides). */

const COMMON = new Set([
  "password", "password1", "password123", "12345678", "123456789", "1234567890", "qwerty123",
  "qwertyuiop", "iloveyou", "11111111", "abc12345", "letmein1", "welcome1", "admin123", "marketwave", "marketwave1",
]);

export function passwordProblems(password: string, email = ""): string[] {
  if (password.length < 8) return ["Use at least 8 characters"];
  const problems: string[] = [];
  if (password.length > 128) problems.push("Use at most 128 characters");
  if (!/\p{L}/u.test(password) || !/\p{N}/u.test(password)) problems.push("Include at least one letter and one number");
  const lower = password.toLowerCase();
  if (COMMON.has(lower)) problems.push("This password is too common");
  const localPart = email.trim().toLowerCase().split("@")[0] ?? "";
  if (localPart.length >= 4 && lower.includes(localPart)) problems.push("Do not include your email address");
  return problems;
}

export type Strength = 0 | 1 | 2 | 3 | 4;

/** Rough 0-4 score for the strength meter: length counts most, variety a little. */
export function passwordStrength(password: string): Strength {
  if (!password) return 0;
  let score = 0;
  if (password.length >= 8) score++;
  if (password.length >= 12) score++;
  if (password.length >= 16) score++;
  const classes = [/[a-z]/, /[A-Z]/, /\d/, /[^A-Za-z0-9]/].filter((pattern) => pattern.test(password)).length;
  if (classes >= 3) score++;
  if (COMMON.has(password.toLowerCase())) score = 0;
  return Math.min(score, 4) as Strength;
}

export const STRENGTH_LABELS = ["Too weak", "Weak", "Fair", "Good", "Strong"] as const;
