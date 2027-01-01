package catraca.shared;

import java.util.List;

/** One or more values given by the person are not acceptable. */
public class InvalidFields extends RuntimeException {

    private final List<FieldError> errors;

    public InvalidFields(List<FieldError> errors) {
        super("Invalid fields: " + errors);
        this.errors = List.copyOf(errors);
    }

    public InvalidFields(String field, FieldError.Code code) {
        this(List.of(new FieldError(field, code)));
    }

    public List<FieldError> errors() {
        return errors;
    }
}
