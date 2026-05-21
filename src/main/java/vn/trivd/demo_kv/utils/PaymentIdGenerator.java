package vn.trivd.demo_kv.utils;

import java.util.UUID;

public final class PaymentIdGenerator {

    private PaymentIdGenerator() {
    }

    public static String nextId() {
        return "pay_" + UUID.randomUUID().toString().replace("-", "");
    }
}
