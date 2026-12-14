package com.securebank.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

public final class References {
    private static final SecureRandom RANDOM = new SecureRandom();

    private References() {}

    public static String transaction() {
        byte[] bytes = new byte[10];
        RANDOM.nextBytes(bytes);
        return "SBTXN" + HexFormat.of().formatHex(bytes).toUpperCase();
    }

    public static String accountNumber() {
        return "50" + String.format("%010d", RANDOM.nextLong(10_000_000_000L));
    }

    public static String secretToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String maskAccount(String number) {
        return number == null ? null : "XXXX" + number.substring(number.length() - 4);
    }
}
