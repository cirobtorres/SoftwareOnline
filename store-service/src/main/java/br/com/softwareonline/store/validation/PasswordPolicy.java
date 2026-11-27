package br.com.softwareonline.store.validation;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Password policy (SPEC §5.4), the only place where it is defined in the store-service.
 * Same rules as web/lib/admin/password.ts: 8 to 16 characters, at least one lower-case letter,
 * one upper-case letter, one digit and one special character. Special = anything that is not
 * an ASCII letter, a digit or white space.
 */
public final class PasswordPolicy {
    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 16;

    private static final Pattern LOWER = Pattern.compile("[a-z]");
    private static final Pattern UPPER = Pattern.compile("[A-Z]");
    private static final Pattern DIGIT = Pattern.compile("[0-9]");
    private static final Pattern SPECIAL = Pattern.compile("[^A-Za-z0-9\\s]");

    private PasswordPolicy() {}

    /** Requirements the password does not meet, in pt-BR (empty = valid). */
    public static List<String> missing(String password) {
        String value = password == null ? "" : password;
        List<String> missing = new ArrayList<>();
        if (value.length() < MIN_LENGTH || value.length() > MAX_LENGTH) missing.add("entre 8 e 16 caracteres");
        if (!LOWER.matcher(value).find()) missing.add("uma letra minúscula");
        if (!UPPER.matcher(value).find()) missing.add("uma letra maiúscula");
        if (!DIGIT.matcher(value).find()) missing.add("um número");
        if (!SPECIAL.matcher(value).find()) missing.add("um caractere especial (ex.: ! @ # $ %)");
        return missing;
    }

    public static boolean isValid(String password) {
        return missing(password).isEmpty();
    }

    /** "A senha precisa ter: uma letra maiúscula, um número." */
    public static String message(List<String> missing) {
        return "A senha precisa ter: " + String.join(", ", missing) + ".";
    }
}
