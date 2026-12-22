package com.example.rag.retrieval;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class GitBlob {

    private static final String ALGORITHM = "SHA-1";

    public static String sha(String text) {
        return sha(text.getBytes(StandardCharsets.UTF_8));
    }

    public static String sha(byte[] content) {
        try {
            MessageDigest digest = MessageDigest.getInstance(ALGORITHM);
            digest.update(("blob " + content.length + "\0").getBytes(StandardCharsets.US_ASCII));
            digest.update(content);
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(ALGORITHM + " is not available", e);
        }
    }
}
