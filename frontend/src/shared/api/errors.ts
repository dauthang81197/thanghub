/** An API error that names the input field at fault (RFC 9457 plus a `field` member). */
export class FieldError extends Error {
  constructor(
    public field: string | undefined,
    message: string,
    public status?: number,
  ) {
    super(message);
  }
}

export const GENERIC_ERROR = "Có lỗi xảy ra, hãy thử lại.";

/** What to show for any thrown value: the server's own words, or the fallback. */
export const errorMessage = (e: unknown, fallback = GENERIC_ERROR) => (e instanceof FieldError ? e.message : fallback);

/** The thing being changed no longer exists on the server. */
export const isGone = (e: unknown) => e instanceof FieldError && e.status === 404;
