package vn.trivd.demo_kv.exceptions;

public class IdempotencyConflictException extends RuntimeException {

    private final String paymentId;

    public IdempotencyConflictException(String paymentId) {
        super("Idempotency key conflict with different request payload");
        this.paymentId = paymentId;
    }

    public String getPaymentId() {
        return paymentId;
    }
}
