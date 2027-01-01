package catraca.shared;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Builds several values and reports all the invalid ones at once, instead of stopping at the first. */
public final class Validation {

    private final List<FieldError> errors = new ArrayList<>();

    /** Returns null when the value is invalid; {@link #throwIfInvalid()} must run before it is used. */
    public <T> T collect(Supplier<T> value) {
        try {
            return value.get();
        } catch (InvalidFields invalid) {
            errors.addAll(invalid.errors());
            return null;
        }
    }

    public void throwIfInvalid() {
        if (!errors.isEmpty()) {
            throw new InvalidFields(errors);
        }
    }
}
