package rw.afriteck.pms.payment.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import rw.afriteck.pms.common.enums.EPayableType;
import rw.afriteck.pms.payment.dtos.PaymentTotal;
import rw.afriteck.pms.common.enums.EPaymentMethod;
import rw.afriteck.pms.payment.model.Payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface PaymentRepo extends JpaRepository<Payment, UUID> {

    /** Completed payments of one payable type paid in [from, to), summed per payable, method and recording user. */
    @Query("""
        SELECT new rw.afriteck.pms.payment.dtos.PaymentTotal(p.payableId, p.method, p.createdByUserId, SUM(p.amount))
        FROM Payment p
        WHERE p.payableType = :payableType
        AND p.status = rw.afriteck.pms.payment.enums.EPaymentStatus.COMPLETED
        AND p.paidAt >= :from AND p.paidAt < :to
        GROUP BY p.payableId, p.method, p.createdByUserId
        """)
    List<PaymentTotal> totalsBetween(@Param("payableType") EPayableType payableType,
                                     @Param("from") Instant from, @Param("to") Instant to);

    List<Payment> findByPayableIdAndPayableTypeOrderByPaidAtAsc(UUID payableId, EPayableType payableType);

    List<Payment> findByPayableIdInAndPayableTypeOrderByPaidAtAsc(Collection<UUID> payableIds, EPayableType payableType);


    @Query("""
        SELECT COALESCE(SUM(p.amount), 0) FROM Payment p
        WHERE p.payableId = :payableId
        AND p.payableType = :payableType
        AND p.status = 'COMPLETED'
        """)
    BigDecimal sumActiveAmountByPayableId(
            @Param("payableId") UUID payableId,
            @Param("payableType") EPayableType payableType);

    @Query("""
        SELECT COALESCE(SUM(p.amount), 0) FROM Payment p
        WHERE p.payableId IN :payableIds
        AND p.payableType = :payableType
        AND p.method = :method
        AND p.status = 'COMPLETED'
        """)
    BigDecimal sumAmountByPayableIdsAndTypeAndMethod(
            @Param("payableIds") List<UUID> payableIds,
            @Param("payableType") EPayableType payableType,
            @Param("method") EPaymentMethod method);
}