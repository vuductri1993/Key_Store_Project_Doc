package vn.trivd.demo_kv.documents.data;

import vn.trivd.demo_kv.enums.PaymentResponseCode;
import vn.trivd.demo_kv.enums.PaymentStatus;

public class PaymentResponse {

    private PaymentResponseCode code;
    private String message;
    private String paymentId;
    private PaymentStatus status;
    private String originalResult;
    private String pspRef;
    private Long amount;
    private String currency;

    public PaymentResponseCode getCode() {
        return code;
    }

    public void setCode(PaymentResponseCode code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getPaymentId() {
        return paymentId;
    }

    public void setPaymentId(String paymentId) {
        this.paymentId = paymentId;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public void setStatus(PaymentStatus status) {
        this.status = status;
    }

    public String getOriginalResult() {
        return originalResult;
    }

    public void setOriginalResult(String originalResult) {
        this.originalResult = originalResult;
    }

    public String getPspRef() {
        return pspRef;
    }

    public void setPspRef(String pspRef) {
        this.pspRef = pspRef;
    }

    public Long getAmount() {
        return amount;
    }

    public void setAmount(Long amount) {
        this.amount = amount;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }
}
