package za.co.kasiconnect.identity;

import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;

import za.co.kasiconnect.common.error.ApiException;

/** South African numbers, stored as +27XXXXXXXXX. */
public final class PhoneNumbers {

    private static final Pattern VALID = Pattern.compile("\\+27[1-8]\\d{8}");

    private PhoneNumbers() {
    }

    public static String normalise(String raw) {
        String digits = raw == null ? "" : raw.replaceAll("[\\s()-]", "");
        if (digits.startsWith("0") && digits.length() == 10) {
            digits = "+27" + digits.substring(1);
        } else if (digits.startsWith("27") && digits.length() == 11) {
            digits = "+" + digits;
        }
        if (!VALID.matcher(digits).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PHONE", "Enter a valid South African number.");
        }
        return digits;
    }
}
