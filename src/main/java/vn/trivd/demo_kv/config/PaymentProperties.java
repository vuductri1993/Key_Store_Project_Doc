package vn.trivd.demo_kv.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "payment")
public class PaymentProperties {

    private Idempotency idempotency = new Idempotency();
    private Psp psp = new Psp();

    public Idempotency getIdempotency() {
        return idempotency;
    }

    public void setIdempotency(Idempotency idempotency) {
        this.idempotency = idempotency;
    }

    public Psp getPsp() {
        return psp;
    }

    public void setPsp(Psp psp) {
        this.psp = psp;
    }

    public static class Idempotency {
        private long ttlSeconds = 86400;
        private String keyPrefix = "idem";
        private String paymentIndexPrefix = "pay";

        public long getTtlSeconds() {
            return ttlSeconds;
        }

        public void setTtlSeconds(long ttlSeconds) {
            this.ttlSeconds = ttlSeconds;
        }

        public String getKeyPrefix() {
            return keyPrefix;
        }

        public void setKeyPrefix(String keyPrefix) {
            this.keyPrefix = keyPrefix;
        }

        public String getPaymentIndexPrefix() {
            return paymentIndexPrefix;
        }

        public void setPaymentIndexPrefix(String paymentIndexPrefix) {
            this.paymentIndexPrefix = paymentIndexPrefix;
        }
    }

    public static class Psp {
        private long mockDelayMs;
        private String mockFailOrderIds = "ord_fail";

        public long getMockDelayMs() {
            return mockDelayMs;
        }

        public void setMockDelayMs(long mockDelayMs) {
            this.mockDelayMs = mockDelayMs;
        }

        public String getMockFailOrderIds() {
            return mockFailOrderIds;
        }

        public void setMockFailOrderIds(String mockFailOrderIds) {
            this.mockFailOrderIds = mockFailOrderIds;
        }
    }
}
