package com.example.tasktracker;

import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {
    final HttpStatus status;
    public ApiException(HttpStatus status, String message) { super(message); this.status = status; }
    static ApiException bad(String message) { return new ApiException(HttpStatus.BAD_REQUEST, message); }
    static ApiException notFound(String resource) { return new ApiException(HttpStatus.NOT_FOUND, resource + " not found"); }
    static ApiException forbidden() { return new ApiException(HttpStatus.FORBIDDEN, "You do not have permission for this action"); }
    static ApiException conflict(String message) { return new ApiException(HttpStatus.CONFLICT, message); }
    static ApiException unauthorized() { return new ApiException(HttpStatus.UNAUTHORIZED, "Invalid credentials"); }
}
