package vn.trivd.demo_kv.utils;

import vn.trivd.demo_kv.request.CreatePaymentRequest;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public final class RequestHashUtil {

    private RequestHashUtil() {
    }

    public static String hash(CreatePaymentRequest request) {
        String raw = request.getMerchantId() + "|"
                + request.getOrderId() + "|"
                + request.getAmount() + "|"
                + request.getCurrency();
        return sha256(raw);
    }

    private static String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
