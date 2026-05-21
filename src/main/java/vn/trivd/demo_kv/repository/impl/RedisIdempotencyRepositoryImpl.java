package vn.trivd.demo_kv.repository.impl;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;
import vn.trivd.demo_kv.config.PaymentProperties;
import vn.trivd.demo_kv.documents.data.PaymentRecord;
import vn.trivd.demo_kv.enums.PaymentStatus;
import vn.trivd.demo_kv.repository.IdempotencyRepository;
import vn.trivd.demo_kv.utils.PaymentRecordMapper;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

@Repository
public class RedisIdempotencyRepositoryImpl implements IdempotencyRepository {

    private static final String HASH_FIELD_PAYMENT_ID = "paymentId";

    private final StringRedisTemplate redis;
    private final PaymentProperties properties;

    public RedisIdempotencyRepositoryImpl(StringRedisTemplate redis, PaymentProperties properties) {
        this.redis = redis;
        this.properties = properties;
    }

    @Override
    public boolean tryCreatePending(String idempotencyRedisKey, PaymentRecord record, long ttlSeconds) {
        Boolean created = redis.opsForHash().putIfAbsent(
                idempotencyRedisKey,
                HASH_FIELD_PAYMENT_ID,
                record.getPaymentId()
        );
        if (!Boolean.TRUE.equals(created)) {
            return false;
        }
        redis.opsForHash().putAll(idempotencyRedisKey, PaymentRecordMapper.toMap(record));
        redis.expire(idempotencyRedisKey, Duration.ofSeconds(ttlSeconds));
        return true;
    }

    @Override
    public Optional<PaymentRecord> findByIdempotencyKey(String idempotencyRedisKey) {
        Map<Object, Object> entries = redis.opsForHash().entries(idempotencyRedisKey);
        if (entries == null || entries.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(PaymentRecordMapper.fromMap(entries));
    }

    @Override
    public Optional<PaymentRecord> findByPaymentId(String paymentId) {
        String indexKey = paymentIndexKey(paymentId);
        String idempotencyKey = redis.opsForValue().get(indexKey);
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return Optional.empty();
        }
        return findByIdempotencyKey(idempotencyKey);
    }

    @Override
    public boolean updateStatusIfPending(String idempotencyRedisKey, PaymentStatus newStatus, String pspRef) {
        PaymentRecord current = findByIdempotencyKey(idempotencyRedisKey).orElse(null);
        if (current == null || current.getStatus() != PaymentStatus.PENDING) {
            return false;
        }
        current.setStatus(newStatus);
        current.setPspRef(pspRef);
        current.setUpdatedAt(System.currentTimeMillis());
        redis.opsForHash().putAll(idempotencyRedisKey, PaymentRecordMapper.toMap(current));
        return true;
    }

    @Override
    public void savePaymentIndex(String paymentId, String idempotencyRedisKey, long ttlSeconds) {
        redis.opsForValue().set(paymentIndexKey(paymentId), idempotencyRedisKey, Duration.ofSeconds(ttlSeconds));
    }

    private String paymentIndexKey(String paymentId) {
        return properties.getIdempotency().getPaymentIndexPrefix() + ":" + paymentId;
    }
}
