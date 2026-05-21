package vn.trivd.demo_kv.repository;

import vn.trivd.demo_kv.documents.data.PaymentRecord;
import vn.trivd.demo_kv.enums.PaymentStatus;

import java.util.Optional;

public interface IdempotencyRepository {

    boolean tryCreatePending(String idempotencyRedisKey, PaymentRecord record, long ttlSeconds);

    Optional<PaymentRecord> findByIdempotencyKey(String idempotencyRedisKey);

    Optional<PaymentRecord> findByPaymentId(String paymentId);

    boolean updateStatusIfPending(String idempotencyRedisKey, PaymentStatus newStatus, String pspRef);

    void savePaymentIndex(String paymentId, String idempotencyRedisKey, long ttlSeconds);
}
