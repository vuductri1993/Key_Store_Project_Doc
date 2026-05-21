package vn.trivd.demo_kv.services;

import vn.trivd.demo_kv.documents.data.PaymentResponse;
import vn.trivd.demo_kv.request.CreatePaymentRequest;

public interface PaymentService {

    PaymentResponse createPayment(CreatePaymentRequest request, String idempotencyKey);

    PaymentResponse getPayment(String paymentId);
}
