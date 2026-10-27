/** RFC 7807 problem details as returned by every MarketWave service. */
export interface Problem {
  type?: string;
  title?: string;
  status: number;
  detail?: string;
  code?: string;
  traceId?: string;
  correlationId?: string;
  errors?: { field: string; message: string }[];
  [extra: string]: unknown;
}

/** Thrown for any non-2xx response; `code` is the stable machine-readable error code. */
export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly problem: Problem;

  constructor(problem: Problem) {
    super(problem.detail ?? problem.title ?? `Request failed (${problem.status})`);
    this.name = "ApiError";
    this.status = problem.status;
    this.code = problem.code ?? "UNKNOWN";
    this.problem = problem;
  }

  /** Field-level validation messages keyed by field name. */
  get fieldErrors(): Record<string, string> {
    return Object.fromEntries((this.problem.errors ?? []).map((error) => [error.field, error.message]));
  }
}

export function isApiError(error: unknown): error is ApiError {
  return error instanceof ApiError;
}

/** A message safe to show to the user for any thrown value. */
export function errorMessage(error: unknown): string {
  // The gateway's rate limiter answers 429 with no explanation of its own.
  if (isApiError(error) && error.status === 429 && !error.problem.detail) return "Too many attempts. Wait a minute and try again.";
  if (isApiError(error)) return error.message;
  if (error instanceof TypeError) return "Can't reach MarketWave right now. Check your connection and try again.";
  return "Something went wrong. Please try again.";
}
