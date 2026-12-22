package com.tdb.prasadam.service;

import com.tdb.prasadam.exception.InvalidFieldException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The one place a phone number is normalised, so storage and search always agree. */
final class PhoneNumbers {

    private static final Pattern INDIAN_MOBILE = Pattern.compile("(?:\\+?91|0)?([6-9][0-9]{9})");

    private PhoneNumbers() {
    }

    /**
     * "+91 98765-43210", "098765 43210" and "9876543210" all become "9876543210". The "+" is optional because
     * an unencoded "+" in a query string arrives as a space.
     */
    static String normalise(String input) {
        Matcher matcher = INDIAN_MOBILE.matcher(input.replaceAll("[\\s-]", ""));
        if (!matcher.matches()) {
            throw new InvalidFieldException("phone",
                    "must be a 10-digit Indian mobile number, optionally prefixed with +91, 91 or 0");
        }
        return matcher.group(1);
    }
}
