package catraca.shared;

public record FieldError(String field, Code code) {

    public enum Code {
        REQUIRED, MALFORMED, TOO_LONG, NOT_IN_FUTURE, TOO_SMALL, TOO_LARGE, BELOW_OCCUPIED
    }
}
