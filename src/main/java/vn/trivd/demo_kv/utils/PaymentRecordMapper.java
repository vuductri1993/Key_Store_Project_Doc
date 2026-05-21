package vn.trivd.demo_kv.utils;

import vn.trivd.demo_kv.documents.data.PaymentRecord;
import vn.trivd.demo_kv.enums.PaymentStatus;

import java.util.HashMap;
import java.util.Map;

public final class PaymentRecordMapper {

    private static final String FIELD_PAYMENT_ID = "paymentId";
    private static final String FIELD_STATUS = "status";
    private static final String FIELD_MERCHANT_ID = "merchantId";
    private static final String FIELD_ORDER_ID = "orderId";
    private static final String FIELD_AMOUNT = "amount";
    private static final String FIELD_CURRENCY = "currency";
    private static final String FIELD_REQUEST_HASH = "requestHash";
    private static final String FIELD_PSP_REF = "pspRef";
    private static final String FIELD_CREATED_AT = "createdAt";
    private static final String FIELD_UPDATED_AT = "updatedAt";

    private PaymentRecordMapper() {
    }

    public static Map<String, String> toMap(PaymentRecord record) {
        Map<String, String> map = new HashMap<>();
        map.put(FIELD_PAYMENT_ID, record.getPaymentId());
        map.put(FIELD_STATUS, record.getStatus().name());
        map.put(FIELD_MERCHANT_ID, record.getMerchantId());
        map.put(FIELD_ORDER_ID, record.getOrderId());
        map.put(FIELD_AMOUNT, String.valueOf(record.getAmount()));
        map.put(FIELD_CURRENCY, record.getCurrency());
        map.put(FIELD_REQUEST_HASH, record.getRequestHash());
        map.put(FIELD_PSP_REF, record.getPspRef() == null ? "" : record.getPspRef());
        map.put(FIELD_CREATED_AT, String.valueOf(record.getCreatedAt()));
        map.put(FIELD_UPDATED_AT, String.valueOf(record.getUpdatedAt()));
        return map;
    }

    public static PaymentRecord fromMap(Map<Object, Object> map) {
        PaymentRecord record = new PaymentRecord();
        record.setPaymentId(string(map, FIELD_PAYMENT_ID));
        record.setStatus(PaymentStatus.valueOf(string(map, FIELD_STATUS)));
        record.setMerchantId(string(map, FIELD_MERCHANT_ID));
        record.setOrderId(string(map, FIELD_ORDER_ID));
        record.setAmount(Long.parseLong(string(map, FIELD_AMOUNT)));
        record.setCurrency(string(map, FIELD_CURRENCY));
        record.setRequestHash(string(map, FIELD_REQUEST_HASH));
        String pspRef = string(map, FIELD_PSP_REF);
        record.setPspRef(pspRef.isEmpty() ? null : pspRef);
        record.setCreatedAt(Long.parseLong(string(map, FIELD_CREATED_AT)));
        record.setUpdatedAt(Long.parseLong(string(map, FIELD_UPDATED_AT)));
        return record;
    }

    private static String string(Map<Object, Object> map, String key) {
        Object value = map.get(key);
        return value == null ? "" : value.toString();
    }
}
