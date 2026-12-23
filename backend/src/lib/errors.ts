export type ErrorCode =
  | "UNAUTHORIZED"
  | "FORBIDDEN"
  | "NOT_FOUND"
  | "VALIDATION_ERROR"
  | "FEATURE_DISABLED"
  | "ACCOUNT_NOT_VERIFIED"
  | "ACCOUNT_NOT_ACTIVATED"
  | "INSUFFICIENT_FUNDS"
  | "INTENT_EXPIRED"
  | "DUPLICATE_OPERATION"
  | "INVALID_STATE"
  | "RATE_LIMITED"
  | "INTERNAL_ERROR";

export class ApiError extends Error {
  constructor(
    public status: number,
    public code: ErrorCode,
    message: string,
  ) {
    super(message);
    this.name = "ApiError";
  }

  toJSON() {
    return { error: { code: this.code, message: this.message } };
  }
}

export const unauthorized = (message = "Authentication required") =>
  new ApiError(401, "UNAUTHORIZED", message);

export const forbidden = (message = "Not permitted") =>
  new ApiError(403, "FORBIDDEN", message);

export const notFound = (message = "Not found") =>
  new ApiError(404, "NOT_FOUND", message);

export const validationError = (message: string) =>
  new ApiError(422, "VALIDATION_ERROR", message);

export const featureDisabled = (message = "This service is not enabled yet") =>
  new ApiError(503, "FEATURE_DISABLED", message);

export const invalidState = (message: string) =>
  new ApiError(409, "INVALID_STATE", message);

export const duplicateOperation = (message = "This operation was already processed") =>
  new ApiError(409, "DUPLICATE_OPERATION", message);

export const insufficientFunds = () =>
  new ApiError(422, "INSUFFICIENT_FUNDS", "Amount plus fee exceeds the available balance");

export const intentExpired = () =>
  new ApiError(422, "INTENT_EXPIRED", "The review has expired. Start a new review.");
