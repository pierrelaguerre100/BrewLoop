package com.doubleshotdevs.brewloop;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.regex.Pattern;

/**
 * Checks sign-in and registration input before it is sent to Firebase Authentication.
 *
 * <p>Each method returns an {@link Error} describing the first problem it finds, or
 * {@code null} when the value is acceptable. Firebase Authentication still has the final
 * say on whether an email address or password is accepted. This class has no Android
 * dependencies, so it is covered by local unit tests.</p>
 *
 * <p><b>Password policy for new passwords.</b> A new password must have at least
 * {@link #MIN_PASSWORD_LENGTH} characters and at least one uppercase letter, one lowercase
 * letter, one number, and one symbol from {@link #PASSWORD_SYMBOLS}. Longer passwords up to
 * {@link #MAX_PASSWORD_LENGTH} characters, spaces, and any other characters are allowed, and
 * the password is never trimmed, so pasted and password-manager passwords work unchanged.
 * The symbol list is the one Firebase Authentication's password policy uses, so a password
 * accepted here would also pass that policy if the project enables it.</p>
 *
 * <p>The policy applies only to new passwords. Sign-in only requires a value, so existing
 * accounts whose older passwords do not meet the policy can still sign in.</p>
 */
public final class CredentialValidator {

    /** Shortest new password accepted. */
    public static final int MIN_PASSWORD_LENGTH = 8;

    /** Longest new password accepted, the most Firebase Authentication allows. */
    public static final int MAX_PASSWORD_LENGTH = 4096;

    /**
     * Characters that count as a symbol in a new password: the non-alphanumeric characters
     * recognized by Firebase Authentication's password policy.
     */
    public static final String PASSWORD_SYMBOLS = "^$*.[]{}()?\"!@#%&/\\,><':;|_~`=+-";

    /** Longest full name accepted, matching the database rules. */
    public static final int MAX_NAME_LENGTH = 100;

    /** Longest email address accepted, as allowed by the email standard. */
    public static final int MAX_EMAIL_LENGTH = 254;

    /** One "@", no spaces, and at least one dot in the domain part. */
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    /** A problem with one input field. */
    public enum Error {
        /** The full name is blank. */
        NAME_REQUIRED,
        /** The full name is longer than {@link #MAX_NAME_LENGTH}. */
        NAME_TOO_LONG,
        /** The email address is blank. */
        EMAIL_REQUIRED,
        /** The email address is not in a valid format or is too long. */
        EMAIL_INVALID,
        /** The password is empty. */
        PASSWORD_REQUIRED,
        /** The new password is shorter than {@link #MIN_PASSWORD_LENGTH}. */
        PASSWORD_TOO_SHORT,
        /** The new password is longer than {@link #MAX_PASSWORD_LENGTH}. */
        PASSWORD_TOO_LONG,
        /** The new password has no uppercase letter. */
        PASSWORD_NEEDS_UPPERCASE,
        /** The new password has no lowercase letter. */
        PASSWORD_NEEDS_LOWERCASE,
        /** The new password has no number. */
        PASSWORD_NEEDS_NUMBER,
        /** The new password has no symbol from {@link #PASSWORD_SYMBOLS}. */
        PASSWORD_NEEDS_SYMBOL,
        /** The confirmation does not match the password. */
        PASSWORDS_DO_NOT_MATCH
    }

    private CredentialValidator() {
        // Static helpers only.
    }

    /**
     * Checks a full name entered during registration.
     *
     * @param name the entered name, which may be {@code null}
     * @return the problem found, or {@code null} if the name is acceptable
     */
    @Nullable
    public static Error validateName(@Nullable String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            return Error.NAME_REQUIRED;
        }
        if (trimmed.length() > MAX_NAME_LENGTH) {
            return Error.NAME_TOO_LONG;
        }
        return null;
    }

    /**
     * Checks an email address entered for sign-in or registration.
     *
     * @param email the entered email address, which may be {@code null}
     * @return the problem found, or {@code null} if the address is acceptable
     */
    @Nullable
    public static Error validateEmail(@Nullable String email) {
        String trimmed = email == null ? "" : email.trim();
        if (trimmed.isEmpty()) {
            return Error.EMAIL_REQUIRED;
        }
        if (trimmed.length() > MAX_EMAIL_LENGTH || !EMAIL_PATTERN.matcher(trimmed).matches()) {
            return Error.EMAIL_INVALID;
        }
        return null;
    }

    /**
     * Checks a password entered on the sign-in screen. The new-password policy is not applied
     * here, so an existing account with an older, weaker password can still sign in.
     *
     * @param password the entered password, which may be {@code null}
     * @return the problem found, or {@code null} if a password was entered
     */
    @Nullable
    public static Error validateSignInPassword(@Nullable String password) {
        return password == null || password.isEmpty() ? Error.PASSWORD_REQUIRED : null;
    }

    /**
     * Checks a new password and its confirmation entered during registration, or in any
     * future screen that sets a new password.
     *
     * <p>The password is checked against the policy described in the class comment first;
     * the confirmation is compared only once the password itself is acceptable. The password
     * is checked exactly as entered, without trimming.</p>
     *
     * @param password     the new password, which may be {@code null}
     * @param confirmation the repeated password, which may be {@code null}
     * @return the problem found, or {@code null} if the password is acceptable
     */
    @Nullable
    public static Error validateNewPassword(@Nullable String password,
                                            @Nullable String confirmation) {
        Error strengthError = checkPasswordStrength(password);
        if (strengthError != null) {
            return strengthError;
        }
        if (!password.equals(confirmation)) {
            return Error.PASSWORDS_DO_NOT_MATCH;
        }
        return null;
    }

    /**
     * Checks a new password against the password policy, without a confirmation.
     *
     * @param password the new password, which may be {@code null}
     * @return the first problem found, or {@code null} if the password meets the policy
     */
    @Nullable
    public static Error checkPasswordStrength(@Nullable String password) {
        if (password == null || password.isEmpty()) {
            return Error.PASSWORD_REQUIRED;
        }
        // Count characters, not UTF-16 units, so an emoji counts once.
        int length = password.codePointCount(0, password.length());
        if (length > MAX_PASSWORD_LENGTH) {
            return Error.PASSWORD_TOO_LONG;
        }
        if (length < MIN_PASSWORD_LENGTH) {
            return Error.PASSWORD_TOO_SHORT;
        }
        boolean hasUppercase = false;
        boolean hasLowercase = false;
        boolean hasNumber = false;
        boolean hasSymbol = false;
        for (int i = 0; i < password.length(); ) {
            int codePoint = password.codePointAt(i);
            if (Character.isUpperCase(codePoint)) {
                hasUppercase = true;
            } else if (Character.isLowerCase(codePoint)) {
                hasLowercase = true;
            } else if (Character.isDigit(codePoint)) {
                hasNumber = true;
            } else if (codePoint < 128 && PASSWORD_SYMBOLS.indexOf(codePoint) >= 0) {
                hasSymbol = true;
            }
            i += Character.charCount(codePoint);
        }
        if (!hasUppercase) {
            return Error.PASSWORD_NEEDS_UPPERCASE;
        }
        if (!hasLowercase) {
            return Error.PASSWORD_NEEDS_LOWERCASE;
        }
        if (!hasNumber) {
            return Error.PASSWORD_NEEDS_NUMBER;
        }
        if (!hasSymbol) {
            return Error.PASSWORD_NEEDS_SYMBOL;
        }
        return null;
    }

    /**
     * Normalizes an email address for sending to Firebase Authentication.
     *
     * @param email the entered email address
     * @return the address without surrounding spaces
     */
    @NonNull
    public static String normalizeEmail(@NonNull String email) {
        return email.trim();
    }
}
