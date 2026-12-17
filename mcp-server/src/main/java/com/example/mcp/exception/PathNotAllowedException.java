package com.example.mcp.exception;

public class PathNotAllowedException extends IllegalArgumentException {

    public PathNotAllowedException(String message) {
        super(message);
    }
}
