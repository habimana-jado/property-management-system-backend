package rw.afriteck.pms.expense.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import rw.afriteck.pms.expense.enums.EVendorBillStatus;
import rw.afriteck.pms.expense.model.VendorBill;
import rw.afriteck.pms.expense.model.VendorBillLine;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VendorBillRepository extends JpaRepository<VendorBill, UUID>, JpaSpecificationExecutor<VendorBill> {

    /** Payments, voids and cancellations all start here, so two of them can never act on the same bill together. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from VendorBill b where b.id = :id")
    Optional<VendorBill> findByIdForUpdate(@Param("id") UUID id);

    boolean existsByVendorIdAndVendorInvoiceNoAndStatusNot(UUID vendorId, String vendorInvoiceNo, EVendorBillStatus status);

    @Override
    @EntityGraph(attributePaths = "vendor")
    Page<VendorBill> findAll(Specification<VendorBill> spec, Pageable pageable);

    @Query("select b from VendorBill b join fetch b.vendor where b.status in :statuses")
    List<VendorBill> findOpenWithVendor(@Param("statuses") List<EVendorBillStatus> statuses);

    @Query("""
            select l from VendorBillLine l
            join fetch l.category
            join fetch l.bill b
            where b.status <> :excluded and b.billDate between :from and :to
            """)
    List<VendorBillLine> findLinesInRange(@Param("excluded") EVendorBillStatus excluded,
                                          @Param("from") LocalDate from,
                                          @Param("to") LocalDate to);
}
