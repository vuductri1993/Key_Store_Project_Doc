package vn.trivd.demo_kv.services.impl;

import org.springframework.stereotype.Service;
import vn.trivd.demo_kv.config.PaymentProperties;
import vn.trivd.demo_kv.documents.data.PaymentRecord;
import vn.trivd.demo_kv.enums.PaymentStatus;
import vn.trivd.demo_kv.services.PspService;

import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class MockPspServiceImpl implements PspService {

    private final PaymentProperties properties;

    public MockPspServiceImpl(PaymentProperties properties) {
        this.properties = properties;
    }

    @Override
    public PspChargeResult charge(PaymentRecord record) {
        sleepIfConfigured();
        if (shouldFail(record.getOrderId())) {
            return new PspChargeResult(PaymentStatus.FAILED, null);
        }
        String pspRef = "mock_psp_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return new PspChargeResult(PaymentStatus.SUCCESS, pspRef);
    }

    private void sleepIfConfigured() {
        long delay = properties.getPsp().getMockDelayMs();
        if (delay <= 0) {
            return;
        }
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private boolean shouldFail(String orderId) {
        String configured = properties.getPsp().getMockFailOrderIds();
        if (configured == null || configured.isBlank()) {
            return false;
        }
        Set<String> failOrders = Arrays.stream(configured.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
        return failOrders.contains(orderId);
    }
}
