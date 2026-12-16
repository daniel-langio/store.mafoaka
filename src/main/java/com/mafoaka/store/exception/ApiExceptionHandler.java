package com.mafoaka.store.exception;

import com.mafoaka.store.endpoint.rest.model.ErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

/** Maps the exceptions of the REST controllers to the Error model of doc/api.yml. */
@RestControllerAdvice(basePackages = "com.mafoaka.store.endpoint.rest")
public class ApiExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ErrorResponse> handle(ApiException e) {
        return ResponseEntity.status(e.status()).body(new ErrorResponse(e.status().value(), e.getMessage()));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ErrorResponse> handleWrongType(MethodArgumentTypeMismatchException e) {
        String type = e.getRequiredType() == null ? "value" : e.getRequiredType().getSimpleName();
        return handle(new BadRequestException("The parameter " + e.getName() + " is invalid: '" + e.getValue() + "' is not a valid " + type + "."));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException e) {
        return handle(new BadRequestException("The request body is missing or is not valid JSON."));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    ResponseEntity<ErrorResponse> handleMissingParameter(MissingServletRequestParameterException e) {
        return handle(new BadRequestException("The parameter " + e.getParameterName() + " is required."));
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    ResponseEntity<ErrorResponse> handleMissingPart(MissingServletRequestPartException e) {
        return handle(new BadRequestException("The part " + e.getRequestPartName() + " is required."));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ErrorResponse> handleTooLarge(MaxUploadSizeExceededException e) {
        return handle(new BadRequestException("Upload too large (an image is 5 MB at most, a product file 25 MB, and a request 32 MB in total)."));
    }

    /** A fault of the server: the cause stays in the log, the caller gets a sentence that gives nothing away. */
    @ExceptionHandler(RuntimeException.class)
    ResponseEntity<ErrorResponse> handleUnexpected(RuntimeException e) {
        log.error("unexpected error in a REST controller", e);
        return handle(new InternalServerException("Something went wrong on our side. Try again later."));
    }
}
