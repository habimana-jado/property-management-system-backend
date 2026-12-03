package rw.afriteck.pms.expense.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import rw.afriteck.pms.expense.model.VendorPayment;

import java.util.List;
import java.util.UUID;

public interface VendorPaymentRepository extends JpaRepository<VendorPayment, UUID> {

    List<VendorPayment> findByBillIdOrderByCreatedAtAsc(UUID billId);
}
