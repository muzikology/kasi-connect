package za.co.kasiconnect.identity;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import za.co.kasiconnect.common.error.ApiException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdentityRulesTest {

    @ParameterizedTest
    @ValueSource(strings = { "082 123 4567", "27821234567", "+27 (82) 123-4567" })
    void southAfricanNumbersAreNormalised(String input) {
        assertThat(PhoneNumbers.normalise(input)).isEqualTo("+27821234567");
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "12345", "+44 7911 123456", "0821234567x" })
    void otherInputIsRefused(String input) {
        assertThatThrownBy(() -> PhoneNumbers.normalise(input)).isInstanceOf(ApiException.class);
    }

    @Test
    void totpMatchesTheRfc6238Vector() {
        byte[] secret = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

        assertThat(Totp.code(secret, 59 / 30)).isEqualTo("287082");
    }
}
