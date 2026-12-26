package rw.afriteck.pms.restaurant.service;

import org.springframework.transaction.annotation.Transactional;
import rw.afriteck.pms.restaurant.dtos.*;

import org.springframework.data.domain.Page;
import rw.afriteck.pms.common.discount.ApplyDiscountRequest;
import rw.afriteck.pms.common.discount.DiscountInfo;
import org.springframework.data.domain.Pageable;
import java.util.Optional;
import java.util.UUID;

public interface TableBillService {
    TableBillResponse requestBill(UUID tableId);

    /** Id of the table's OPEN / BILL_REQUESTED / PARTIALLY_PAID bill, if any (branch-checked). */
     Optional<UUID> findActiveBillId(UUID tableId);

    BillSnapshotResponse requestBillItemsCombined(UUID tableId);

    TableBillResponse recordPayment(UUID tableBillId, RecordPaymentRequest request);

    TableBillResponse compBill(UUID tableBillId, CompBillRequest request);

    TableBillResponse closeBillOnCredit(UUID tableBillId, CloseOnCreditRequest request);

    /** Bill history, newest first. A branch-bound caller only ever sees its own branch. */
    Page<BillSummaryResponse> searchBills(BillSearchCriteria criteria, Pageable pageable);

    /** One bill with its lines, payments and how it was closed (branch-checked). */
    BillDetailResponse getBillDetail(UUID tableBillId);

    /**
     * Gives the bill a whole-bill discount (percent or fixed amount) with a reason, replacing any earlier one. Only an
     * unpaid OPEN / BILL_REQUESTED bill qualifies: a discount after money has been received would change what is owed.
     */
    DiscountInfo applyDiscount(UUID tableBillId, ApplyDiscountRequest request);

    /** Takes the discount off again (same state rules as applying it). */
    DiscountInfo removeDiscount(UUID tableBillId);

    /** The discount of a bill (type is null when there is none). Branch-checked. */
    DiscountInfo discountOf(UUID tableBillId);
}
