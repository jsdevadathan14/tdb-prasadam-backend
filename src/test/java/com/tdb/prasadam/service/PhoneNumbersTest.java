package com.tdb.prasadam.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tdb.prasadam.exception.InvalidFieldException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PhoneNumbersTest {

    @ParameterizedTest
    @ValueSource(strings = {"9876543210", "+919876543210", " 919876543210", "+91 98765-43210", "09876543210", " 98765 43210 "})
    @DisplayName("Every accepted way of writing a number gives the same 10 digits")
    void normalises(String input) {
        assertThat(PhoneNumbers.normalise(input)).isEqualTo("9876543210");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "12345", "5876543210", "98765432101", "+449876543210", "98765abcde", "९८७६५४३२१०"})
    @DisplayName("Anything else is rejected against the phone field")
    void rejects(String input) {
        assertThatThrownBy(() -> PhoneNumbers.normalise(input))
                .isInstanceOfSatisfying(InvalidFieldException.class,
                        ex -> assertThat(ex.getField()).isEqualTo("phone"));
    }
}
