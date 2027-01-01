package catraca.shared;

public record FieldError(String field, Code code) {

    public enum Code {
        REQUIRED, MALFORMED, TOO_LONG
    }
}
