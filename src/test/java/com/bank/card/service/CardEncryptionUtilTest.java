package com.bank.card.service;

import com.bank.card.util.CardEncryptionUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.*;

@DisplayName("CardEncryptionUtil Unit Tests")
class CardEncryptionUtilTest {

    private CardEncryptionUtil encryptionUtil;

    @BeforeEach
    void setUp() {
        encryptionUtil = new CardEncryptionUtil();
        ReflectionTestUtils.setField(encryptionUtil, "encryptionKey", "mySecretEncKey16");
    }

    @Test
    @DisplayName("Should encrypt and decrypt card number correctly")
    void encryptDecrypt_Success() {
        String original = "1234567890123456";

        String encrypted = encryptionUtil.encrypt(original);
        String decrypted = encryptionUtil.decrypt(encrypted);

        assertThat(encrypted).isNotEqualTo(original);
        assertThat(decrypted).isEqualTo(original);
    }

    @Test
    @DisplayName("Each encryption should produce different ciphertext (IV randomness)")
    void encrypt_ProducesUniqueResults() {
        String cardNumber = "1234567890123456";

        String enc1 = encryptionUtil.encrypt(cardNumber);
        String enc2 = encryptionUtil.encrypt(cardNumber);

        assertThat(enc1).isNotEqualTo(enc2);
        assertThat(encryptionUtil.decrypt(enc1)).isEqualTo(cardNumber);
        assertThat(encryptionUtil.decrypt(enc2)).isEqualTo(cardNumber);
    }

    @Test
    @DisplayName("Should mask card number correctly")
    void mask_Success() {
        String masked = encryptionUtil.mask("1234567890123456");
        assertThat(masked).isEqualTo("**** **** **** 3456");
    }

    @Test
    @DisplayName("Should mask card number with spaces")
    void mask_WithSpaces_Success() {
        String masked = encryptionUtil.mask("1234 5678 9012 3456");
        assertThat(masked).isEqualTo("**** **** **** 3456");
    }

    @Test
    @DisplayName("Should throw exception for invalid card number")
    void mask_InvalidCardNumber_ThrowsException() {
        assertThatThrownBy(() -> encryptionUtil.mask("123"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
