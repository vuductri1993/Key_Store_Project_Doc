package vn.trivd.demo_kv.services.impl;

import org.springframework.stereotype.Service;
import vn.trivd.demo_kv.component.PaymentResponseFactory;
import vn.trivd.demo_kv.config.PaymentProperties;
import vn.trivd.demo_kv.constants.RedisConstants;
import vn.trivd.demo_kv.documents.data.PaymentRecord;
import vn.trivd.demo_kv.documents.data.PaymentResponse;
import vn.trivd.demo_kv.enums.PaymentStatus;
import vn.trivd.demo_kv.exceptions.IdempotencyConflictException;
import vn.trivd.demo_kv.exceptions.PaymentNotFoundException;
import vn.trivd.demo_kv.repository.IdempotencyRepository;
import vn.trivd.demo_kv.request.CreatePaymentRequest;
import vn.trivd.demo_kv.services.PaymentService;
import vn.trivd.demo_kv.services.PspService;
import vn.trivd.demo_kv.utils.PaymentIdGenerator;
import vn.trivd.demo_kv.utils.RequestHashUtil;

@Service
public class PaymentServiceImpl implements PaymentService {

    private final IdempotencyRepository idempotencyRepository;
    private final PspService pspService;
    private final PaymentProperties properties;
    private final PaymentResponseFactory responseFactory;

    public PaymentServiceImpl(
            IdempotencyRepository idempotencyRepository,
            PspService pspService,
            PaymentProperties properties,
            PaymentResponseFactory responseFactory
    ) {
        this.idempotencyRepository = idempotencyRepository;
        this.pspService = pspService;
        this.properties = properties;
        this.responseFactory = responseFactory;
    }

    @Override
    public PaymentResponse createPayment(CreatePaymentRequest request, String idempotencyKey) {
        String redisKey = buildIdempotencyKey(request.getMerchantId(), idempotencyKey);
        String requestHash = RequestHashUtil.hash(request);
        long ttl = properties.getIdempotency().getTtlSeconds();

        PaymentRecord pending = buildPendingRecord(request, requestHash);
        boolean created = idempotencyRepository.tryCreatePending(redisKey, pending, ttl);

        if (!created) {
            return handleExisting(redisKey, requestHash);
        }

        idempotencyRepository.savePaymentIndex(pending.getPaymentId(), redisKey, ttl);

        PspService.PspChargeResult chargeResult = pspService.charge(pending);
        idempotencyRepository.updateStatusIfPending(
                redisKey,
                chargeResult.status(),
                chargeResult.pspRef()
        );

        PaymentRecord finalRecord = idempotencyRepository.findByIdempotencyKey(redisKey)
                .orElseThrow(() -> new IllegalStateException("Payment record missing after charge"));

        return mapFirstTimeResponse(finalRecord);
    }

    @Override
    public PaymentResponse getPayment(String paymentId) {
        PaymentRecord record = idempotencyRepository.findByPaymentId(paymentId)
                .orElseThrow(() -> new PaymentNotFoundException(paymentId));
        return mapLookupResponse(record);
    }

    private PaymentResponse handleExisting(String redisKey, String requestHash) {
        PaymentRecord existing = idempotencyRepository.findByIdempotencyKey(redisKey)
                .orElseThrow(() -> new IllegalStateException("Idempotency key exists but record missing"));

        if (!existing.getRequestHash().equals(requestHash)) {
            throw new IdempotencyConflictException(existing.getPaymentId());
        }

        return mapLookupResponse(existing);
    }

    private PaymentResponse mapLookupResponse(PaymentRecord record) {
        if (record.getStatus() == PaymentStatus.PENDING) {
            return responseFactory.processing(record);
        }
        return responseFactory.alreadyProcessed(record);
    }

    private PaymentResponse mapFirstTimeResponse(PaymentRecord record) {
        return switch (record.getStatus()) {
            case SUCCESS -> responseFactory.success(record);
            case FAILED -> responseFactory.failed(record);
            case PENDING -> responseFactory.processing(record);
        };
    }

    private PaymentRecord buildPendingRecord(CreatePaymentRequest request, String requestHash) {
        long now = System.currentTimeMillis();
        PaymentRecord record = new PaymentRecord();
        record.setPaymentId(PaymentIdGenerator.nextId());
        record.setStatus(PaymentStatus.PENDING);
        record.setMerchantId(request.getMerchantId());
        record.setOrderId(request.getOrderId());
        record.setAmount(request.getAmount());
        record.setCurrency(request.getCurrency());
        record.setRequestHash(requestHash);
        record.setPspRef(null);
        record.setCreatedAt(now);
        record.setUpdatedAt(now);
        return record;
    }

    private String buildIdempotencyKey(String merchantId, String idempotencyKey) {
        return properties.getIdempotency().getKeyPrefix()
                + RedisConstants.IDEM_KEY_SEPARATOR
                + merchantId
                + RedisConstants.IDEM_KEY_SEPARATOR
                + idempotencyKey;
    }
}
