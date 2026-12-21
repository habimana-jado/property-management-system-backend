package rw.afriteck.pms.restaurant.service;

import org.springframework.transaction.annotation.Transactional;
import rw.afriteck.pms.restaurant.dtos.*;

import org.springframework.data.domain.Page;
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
}
