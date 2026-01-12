package br.com.assinaturas.service;

public enum PaymentMode {
    ALWAYS_SUCCESS,
    ALWAYS_FAIL,
    FAIL_THEN_SUCCEED;

    public static PaymentMode fromString(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return valueOf(value.toUpperCase().trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}

