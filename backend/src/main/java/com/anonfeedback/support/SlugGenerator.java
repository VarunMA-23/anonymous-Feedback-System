package com.anonfeedback.support;

import java.security.SecureRandom;

public final class SlugGenerator {

    private static final char[] ALPHABET =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789".toCharArray();
    private static final int SLUG_LENGTH = 8;
    private static final SecureRandom RANDOM = new SecureRandom();

    private SlugGenerator() {
    }

    public static String generate() {
        char[] slug = new char[SLUG_LENGTH];
        for (int index = 0; index < SLUG_LENGTH; index++) {
            slug[index] = ALPHABET[RANDOM.nextInt(ALPHABET.length)];
        }
        return new String(slug);
    }
}
