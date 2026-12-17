package com.example.mcp.validation;

import com.example.mcp.exception.PathNotAllowedException;
import com.example.mcp.config.AccessProperties;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Pattern;

@Component
public class PathPolicy {

    private static final Pattern SAFE = Pattern.compile("[A-Za-z0-9_-][A-Za-z0-9._-]*(/[A-Za-z0-9_-][A-Za-z0-9._-]*)*");

    private final List<String> allowed;

    public PathPolicy(AccessProperties access) {
        this.allowed = List.copyOf(access.allowedPaths());
    }

    public String check(String path) {
        if (path == null || path.isBlank()) {
            throw new PathNotAllowedException("A file path is required");
        }
        String candidate = path.strip();
        if (!SAFE.matcher(candidate).matches() || candidate.contains("..")) {
            throw new PathNotAllowedException("Path is not a plain repository-relative file path: " + path);
        }
        boolean permitted = allowed.stream().anyMatch(rule -> rule.endsWith("/") ? candidate.startsWith(rule) : candidate.equals(rule));
        if (!permitted) {
            throw new PathNotAllowedException("Path is outside the documentation this server may read: " + path);
        }
        return candidate;
    }
}
