package catraca.platform;

import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import catraca.shared.InvalidFields;

@RestControllerAdvice
public class ApiErrorHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiErrorHandler.class);

    @ExceptionHandler
    ResponseEntity<ErrorBody> invalidFields(InvalidFields invalid) {
        return respond(HttpStatus.UNPROCESSABLE_CONTENT, ErrorBody.of(invalid));
    }

    @ExceptionHandler
    ResponseEntity<ErrorBody> unreadableBody(HttpMessageNotReadableException unreadable) {
        return respond(HttpStatus.UNPROCESSABLE_CONTENT, ErrorBody.of("invalid_request"));
    }

    @ExceptionHandler
    ResponseEntity<ErrorBody> unexpected(Exception cause) {
        if (cause instanceof ErrorResponse known && known.getStatusCode().is4xxClientError()) {
            return respond(known.getStatusCode(), ErrorBody.of(codeOf(known.getStatusCode())));
        }
        log.error("Unexpected failure", cause);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, ErrorBody.of("internal_error"));
    }

    private static String codeOf(HttpStatusCode status) {
        return HttpStatus.valueOf(status.value()).name().toLowerCase(Locale.ROOT);
    }

    /** The content type is fixed so that a browser asking for HTML still gets the JSON error. */
    private static ResponseEntity<ErrorBody> respond(HttpStatusCode status, ErrorBody body) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(body);
    }
}
