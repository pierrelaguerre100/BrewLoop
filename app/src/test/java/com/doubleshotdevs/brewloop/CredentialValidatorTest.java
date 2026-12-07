package com.doubleshotdevs.brewloop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/**
 * Tests the sign-in and registration input checks.
 */
public class CredentialValidatorTest {

    @Test
    public void name_blankOrMissing_isRequired() {
        assertEquals(CredentialValidator.Error.NAME_REQUIRED, CredentialValidator.validateName(null));
        assertEquals(CredentialValidator.Error.NAME_REQUIRED, CredentialValidator.validateName("   "));
    }

    @Test
    public void name_overLimit_isTooLong() {
        StringBuilder name = new StringBuilder();
        for (int i = 0; i <= CredentialValidator.MAX_NAME_LENGTH; i++) {
            name.append('a');
        }
        assertEquals(CredentialValidator.Error.NAME_TOO_LONG,
                CredentialValidator.validateName(name.toString()));
    }

    @Test
    public void name_normal_isAccepted() {
        assertNull(CredentialValidator.validateName("  Sam Rivera "));
    }

    @Test
    public void email_checks() {
        assertEquals(CredentialValidator.Error.EMAIL_REQUIRED, CredentialValidator.validateEmail(""));
        assertEquals(CredentialValidator.Error.EMAIL_INVALID, CredentialValidator.validateEmail("sam"));
        assertEquals(CredentialValidator.Error.EMAIL_INVALID, CredentialValidator.validateEmail("sam@host"));
        assertEquals(CredentialValidator.Error.EMAIL_INVALID, CredentialValidator.validateEmail("s am@host.com"));
        assertEquals(CredentialValidator.Error.EMAIL_INVALID, CredentialValidator.validateEmail("a@@b.com"));
        assertNull(CredentialValidator.validateEmail(" sam@example.com "));
    }

    /** A password that meets every rule of the new-password policy. */
    private static final String STRONG = "Brew-loop7";

    @Test
    public void signInPassword_onlyRequiresAValue() {
        assertEquals(CredentialValidator.Error.PASSWORD_REQUIRED,
                CredentialValidator.validateSignInPassword(""));
        assertEquals(CredentialValidator.Error.PASSWORD_REQUIRED,
                CredentialValidator.validateSignInPassword(null));
        assertNull(CredentialValidator.validateSignInPassword("abc"));
    }

    @Test
    public void signInPassword_acceptsOlderPasswordsThatFailTheNewPolicy() {
        // Existing accounts created under the old 6-character rule must still sign in.
        assertNull(CredentialValidator.validateSignInPassword("123456"));
        assertNull(CredentialValidator.validateSignInPassword("abcdef"));
        assertNull(CredentialValidator.validateSignInPassword(" spaced "));
    }

    @Test
    public void newPassword_missing_isRequired() {
        assertEquals(CredentialValidator.Error.PASSWORD_REQUIRED,
                CredentialValidator.validateNewPassword(null, null));
        assertEquals(CredentialValidator.Error.PASSWORD_REQUIRED,
                CredentialValidator.validateNewPassword("", ""));
    }

    @Test
    public void newPassword_lengthBoundary_isEightCharacters() {
        assertEquals(CredentialValidator.Error.PASSWORD_TOO_SHORT,
                CredentialValidator.validateNewPassword("Ab1!xyz", "Ab1!xyz"));
        assertNull(CredentialValidator.validateNewPassword("Ab1!xyzw", "Ab1!xyzw"));
    }

    @Test
    public void newPassword_oldSixCharacterPasswords_areRejected() {
        assertEquals(CredentialValidator.Error.PASSWORD_TOO_SHORT,
                CredentialValidator.validateNewPassword("123456", "123456"));
    }

    @Test
    public void newPassword_eachMissingCharacterType_isReported() {
        assertEquals(CredentialValidator.Error.PASSWORD_NEEDS_UPPERCASE,
                CredentialValidator.validateNewPassword("brew-loop7", "brew-loop7"));
        assertEquals(CredentialValidator.Error.PASSWORD_NEEDS_LOWERCASE,
                CredentialValidator.validateNewPassword("BREW-LOOP7", "BREW-LOOP7"));
        assertEquals(CredentialValidator.Error.PASSWORD_NEEDS_NUMBER,
                CredentialValidator.validateNewPassword("Brew-loopX", "Brew-loopX"));
        assertEquals(CredentialValidator.Error.PASSWORD_NEEDS_SYMBOL,
                CredentialValidator.validateNewPassword("Brewloop77", "Brewloop77"));
    }

    @Test
    public void newPassword_spaceIsAllowedButIsNotASymbol() {
        assertEquals(CredentialValidator.Error.PASSWORD_NEEDS_SYMBOL,
                CredentialValidator.validateNewPassword("Brew loop 7", "Brew loop 7"));
        assertNull(CredentialValidator.validateNewPassword("Brew loop 7!", "Brew loop 7!"));
    }

    @Test
    public void newPassword_isNotTrimmed() {
        String padded = "  " + STRONG + "  ";
        assertNull(CredentialValidator.validateNewPassword(padded, padded));
        // The confirmation must match exactly, including the spaces.
        assertEquals(CredentialValidator.Error.PASSWORDS_DO_NOT_MATCH,
                CredentialValidator.validateNewPassword(padded, STRONG));
    }

    @Test
    public void newPassword_everyPolicySymbol_counts() {
        for (char symbol : CredentialValidator.PASSWORD_SYMBOLS.toCharArray()) {
            String password = "Brewloop7" + symbol;
            assertNull("Symbol " + symbol + " should count",
                    CredentialValidator.checkPasswordStrength(password));
        }
    }

    @Test
    public void newPassword_longPasswords_areAccepted() {
        StringBuilder longest = new StringBuilder(STRONG);
        while (longest.length() < CredentialValidator.MAX_PASSWORD_LENGTH) {
            longest.append('a');
        }
        assertNull(CredentialValidator.checkPasswordStrength(longest.toString()));
        longest.append('a');
        assertEquals(CredentialValidator.Error.PASSWORD_TOO_LONG,
                CredentialValidator.checkPasswordStrength(longest.toString()));
    }

    @Test
    public void newPassword_lengthCountsCharactersNotCodeUnits() {
        // Six ASCII characters plus one emoji (two UTF-16 units) is 7 characters: too short.
        assertEquals(CredentialValidator.Error.PASSWORD_TOO_SHORT,
                CredentialValidator.checkPasswordStrength("Ab1!xy\uD83D\uDE00"));
        assertNull(CredentialValidator.checkPasswordStrength("Ab1!xyz\uD83D\uDE00"));
    }

    @Test
    public void newPassword_mismatch_isReportedOnlyForAStrongPassword() {
        assertEquals(CredentialValidator.Error.PASSWORDS_DO_NOT_MATCH,
                CredentialValidator.validateNewPassword(STRONG, STRONG + "x"));
        assertEquals(CredentialValidator.Error.PASSWORDS_DO_NOT_MATCH,
                CredentialValidator.validateNewPassword(STRONG, null));
        assertNull(CredentialValidator.validateNewPassword(STRONG, STRONG));
    }

    @Test
    public void normalizeEmail_trimsSpaces() {
        assertEquals("sam@example.com", CredentialValidator.normalizeEmail("  sam@example.com\n"));
    }
}
