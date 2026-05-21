package vn.trivd.demo_kv.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.trivd.demo_kv.constants.ApiConstants;
import vn.trivd.demo_kv.documents.data.PaymentResponse;
import vn.trivd.demo_kv.enums.PaymentResponseCode;
import vn.trivd.demo_kv.exceptions.MissingIdempotencyKeyException;
import vn.trivd.demo_kv.request.CreatePaymentRequest;
import vn.trivd.demo_kv.services.PaymentService;

@RestController
@RequestMapping(ApiConstants.API_V1_PAYMENTS)
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(
            @RequestHeader(value = ApiConstants.HEADER_IDEMPOTENCY_KEY, required = false) String idempotencyKey,
            @Valid @RequestBody CreatePaymentRequest request
    ) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new MissingIdempotencyKeyException();
        }
        PaymentResponse response = paymentService.createPayment(request, idempotencyKey.trim());
        return ResponseEntity.status(resolveHttpStatus(response)).body(response);
    }

    @GetMapping("/{paymentId}")
    public ResponseEntity<PaymentResponse> getPayment(@PathVariable String paymentId) {
        PaymentResponse response = paymentService.getPayment(paymentId);
        return ResponseEntity.status(resolveHttpStatus(response)).body(response);
    }

    private HttpStatus resolveHttpStatus(PaymentResponse response) {
        return switch (response.getCode()) {
            case PAYMENT_SUCCESS, PAYMENT_ALREADY_PROCESSED -> HttpStatus.OK;
            case PAYMENT_PROCESSING -> HttpStatus.ACCEPTED;
            case PAYMENT_FAILED -> HttpStatus.UNPROCESSABLE_ENTITY;
            case IDEMPOTENCY_CONFLICT, VALIDATION_ERROR -> HttpStatus.UNPROCESSABLE_ENTITY;
            case PAYMENT_NOT_FOUND -> HttpStatus.NOT_FOUND;
        };
    }
}
