package vn.trivd.demo_kv.exceptions;

public class MissingIdempotencyKeyException extends RuntimeException {

    public MissingIdempotencyKeyException() {
        super("Header Idempotency-Key is required");
    }
}
