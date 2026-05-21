package vn.trivd.demo_kv.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import vn.trivd.demo_kv.documents.data.PaymentResponse;
import vn.trivd.demo_kv.enums.PaymentResponseCode;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MissingIdempotencyKeyException.class)
    public ResponseEntity<PaymentResponse> missingKey(MissingIdempotencyKeyException ex) {
        return ResponseEntity.badRequest().body(error(PaymentResponseCode.VALIDATION_ERROR, ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<PaymentResponse> validation(MethodArgumentNotValidException ex) {
        return ResponseEntity.badRequest().body(error(PaymentResponseCode.VALIDATION_ERROR, "Invalid request body"));
    }

    @ExceptionHandler(IdempotencyConflictException.class)
    public ResponseEntity<PaymentResponse> idempotencyConflict(IdempotencyConflictException ex) {
        PaymentResponse body = error(PaymentResponseCode.IDEMPOTENCY_CONFLICT, "Idempotency key conflict with different payload");
        body.setPaymentId(ex.getPaymentId());
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(body);
    }

    @ExceptionHandler(PaymentNotFoundException.class)
    public ResponseEntity<PaymentResponse> notFound(PaymentNotFoundException ex) {
        PaymentResponse body = error(PaymentResponseCode.PAYMENT_NOT_FOUND, "Payment not found");
        body.setPaymentId(ex.getPaymentId());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    private PaymentResponse error(PaymentResponseCode code, String message) {
        PaymentResponse response = new PaymentResponse();
        response.setCode(code);
        response.setMessage(message);
        return response;
    }
}
