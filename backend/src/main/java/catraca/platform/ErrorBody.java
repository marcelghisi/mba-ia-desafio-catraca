package catraca.platform;

import java.util.List;
import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonInclude;

import catraca.shared.InvalidFields;

/** The only error format of the internal API. {@code fields} is left out when there is nothing to point at. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorBody(String error, List<Field> fields) {

    public record Field(String field, String code) {
    }

    public static ErrorBody of(String error) {
        return new ErrorBody(error, null);
    }

    public static ErrorBody of(InvalidFields invalid) {
        return new ErrorBody("invalid_request", invalid.errors().stream()
                .map(error -> new Field(error.field(), error.code().name().toLowerCase(Locale.ROOT)))
                .toList());
    }
}
