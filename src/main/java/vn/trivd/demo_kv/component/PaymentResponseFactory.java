package vn.trivd.demo_kv.component;

import org.springframework.stereotype.Component;
import vn.trivd.demo_kv.documents.data.PaymentRecord;
import vn.trivd.demo_kv.documents.data.PaymentResponse;
import vn.trivd.demo_kv.enums.PaymentResponseCode;
import vn.trivd.demo_kv.enums.PaymentStatus;

@Component
public class PaymentResponseFactory {

    public PaymentResponse processing(PaymentRecord record) {
        PaymentResponse response = base(record);
        response.setCode(PaymentResponseCode.PAYMENT_PROCESSING);
        response.setMessage("Giao dịch đang xử lý.");
        response.setStatus(PaymentStatus.PENDING);
        return response;
    }

    public PaymentResponse alreadyProcessed(PaymentRecord record) {
        PaymentResponse response = base(record);
        response.setCode(PaymentResponseCode.PAYMENT_ALREADY_PROCESSED);
        response.setMessage("Giao dịch đã được xử lý.");
        response.setStatus(record.getStatus());
        response.setOriginalResult(record.getStatus().name());
        response.setPspRef(record.getPspRef());
        return response;
    }

    public PaymentResponse success(PaymentRecord record) {
        PaymentResponse response = base(record);
        response.setCode(PaymentResponseCode.PAYMENT_SUCCESS);
        response.setMessage("Thanh toán thành công.");
        response.setStatus(PaymentStatus.SUCCESS);
        response.setPspRef(record.getPspRef());
        return response;
    }

    public PaymentResponse failed(PaymentRecord record) {
        PaymentResponse response = base(record);
        response.setCode(PaymentResponseCode.PAYMENT_FAILED);
        response.setMessage("Thanh toán thất bại.");
        response.setStatus(PaymentStatus.FAILED);
        response.setPspRef(record.getPspRef());
        return response;
    }

    public PaymentResponse fromRecord(PaymentRecord record) {
        return switch (record.getStatus()) {
            case PENDING -> processing(record);
            case SUCCESS -> success(record);
            case FAILED -> failed(record);
        };
    }

    private PaymentResponse base(PaymentRecord record) {
        PaymentResponse response = new PaymentResponse();
        response.setPaymentId(record.getPaymentId());
        response.setAmount(record.getAmount());
        response.setCurrency(record.getCurrency());
        return response;
    }
}
