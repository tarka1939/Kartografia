package dev.kartografia.routing.api;

import org.springframework.http.HttpStatus;

/** An expected failure with a stable {@code code} that the frontend translates (ADR-0004). The message is English. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }

    public static ApiException graphNotReady() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "GRAPH_NOT_READY",
                "The routing graph is not loaded yet. Check that Neo4j is running and the graph is imported.");
    }
}
