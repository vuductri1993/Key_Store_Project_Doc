package vn.trivd.demo_kv.services;

import vn.trivd.demo_kv.documents.data.PaymentRecord;
import vn.trivd.demo_kv.enums.PaymentStatus;

public interface PspService {

    PspChargeResult charge(PaymentRecord record);

    record PspChargeResult(PaymentStatus status, String pspRef) {
    }
}
