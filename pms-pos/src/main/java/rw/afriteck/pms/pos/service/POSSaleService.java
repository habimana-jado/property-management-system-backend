package rw.afriteck.pms.pos.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;
import rw.afriteck.pms.pos.enums.ESaleStatus;
import rw.afriteck.pms.pos.dtos.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface POSSaleService {

    POSSaleResponse create(CreateSaleRequest request);

    POSSaleResponse addItem(UUID saleId, AddSaleItemRequest request);

    POSSaleResponse updateItemQuantity(UUID saleId, UUID itemId, UpdateSaleItemQuantityRequest request);

    POSSaleResponse removeItem(UUID saleId, UUID itemId);

    POSSaleResponse hold(UUID saleId);

    POSSaleResponse resume(UUID saleId);

    POSSaleResponse cancel(UUID saleId);

    POSSaleResponse complete(UUID saleId, CompleteSaleRequest request);

    @Transactional
    POSCreditSaleResponse completeOnCredit(UUID saleId, CompleteSaleOnCreditRequest request);

    POSSaleResponse findById(UUID saleId);

    /**
     * Gives a DRAFT sale a whole-sale discount (percent or fixed amount) with a reason, replacing any earlier one.
     * The discount follows the cart: a percentage is recomputed when items change, a fixed amount stays.
     */
    POSSaleResponse applyDiscount(UUID saleId, rw.afriteck.pms.common.discount.ApplyDiscountRequest request);

    /** Takes the discount off a DRAFT sale. */
    POSSaleResponse removeDiscount(UUID saleId);

    /** The discount rule, amount and reason of a sale (type is null when there is none). Branch-checked. */
    rw.afriteck.pms.common.discount.DiscountInfo discountOf(UUID saleId);

    /** How a sale was paid: the payments by method and the amount put on credit. */
    POSSalePaymentsResponse paymentsOf(UUID saleId);

    /** The same for many sales at once (a page of the sales list), keyed by sale id; one query for all payments. */
    java.util.Map<UUID, POSSalePaymentsResponse> paymentsOf(java.util.Collection<UUID> saleIds);

    /** Draft and held sales of one register session, oldest first (what a cashier can still work on). */
    List<POSSaleSummaryResponse> findOpenBySession(UUID sessionId);

    /**
     * Sales of one branch, newest first. Every filter except the branch is optional; dates are inclusive and compare
     * against the day the sale was started.
     */
    Page<POSSaleSummaryResponse> search(UUID hotelBranchId, ESaleStatus status, UUID registerSessionId,
                                        LocalDate from, LocalDate to, Pageable pageable);
}
