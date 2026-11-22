package usecase;

/** Provider-independent failure that controllers/presenters can translate into a UI message. */
public final class RecipeDataAccessException extends RuntimeException {
    public enum Reason { AUTHENTICATION, QUOTA_EXCEEDED, RATE_LIMITED, NETWORK, INVALID_RESPONSE, PROVIDER_ERROR }
    private final Reason reason;
    private final int statusCode;

    public RecipeDataAccessException(Reason reason, int statusCode, String message) {
        super(message);
        this.reason = reason;
        this.statusCode = statusCode;
    }

    public Reason getReason() { return reason; }
    /** HTTP status, or zero if no HTTP response was received. */
    public int getStatusCode() { return statusCode; }
}
