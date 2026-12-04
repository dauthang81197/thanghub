package com.thanghub.core.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** RFC 9457 errors for controllers, naming the input field that is wrong. */
public final class ApiProblem {
    private ApiProblem() {}

    public static ErrorResponseException badRequest(String field, String detail) {
        return of(HttpStatus.BAD_REQUEST, field, detail);
    }

    public static ErrorResponseException conflict(String field, String detail) {
        return of(HttpStatus.CONFLICT, field, detail);
    }

    public static ErrorResponseException tooLarge(String field, String detail) {
        return of(HttpStatus.PAYLOAD_TOO_LARGE, field, detail);
    }

    public static ErrorResponseException notFound(String detail) {
        return new ErrorResponseException(HttpStatus.NOT_FOUND,
                ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, detail), null);
    }

    /** A failure that is not about one field, such as a service this one depends on. */
    public static ErrorResponseException of(HttpStatus status, String detail) {
        return new ErrorResponseException(status, ProblemDetail.forStatusAndDetail(status, detail), null);
    }

    private static ErrorResponseException of(HttpStatus status, String field, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("field", field);
        return new ErrorResponseException(status, problem, null);
    }
}
