package rw.afriteck.pms.expense.repository;

import org.springframework.data.jpa.domain.Specification;
import rw.afriteck.pms.expense.enums.EVendorBillStatus;
import rw.afriteck.pms.expense.model.VendorBill;

import java.time.LocalDate;
import java.util.UUID;

/** Optional filters for the bill list. A null argument means "no restriction". */
public final class VendorBillSpecs {

    private VendorBillSpecs() {}

    public static Specification<VendorBill> status(EVendorBillStatus status) {
        return (root, query, cb) -> status == null ? null : cb.equal(root.get("status"), status);
    }

    public static Specification<VendorBill> vendor(UUID vendorId) {
        return (root, query, cb) -> vendorId == null ? null : cb.equal(root.get("vendor").get("id"), vendorId);
    }

    public static Specification<VendorBill> branch(UUID branchId) {
        return (root, query, cb) -> branchId == null ? null : cb.equal(root.get("branchId"), branchId);
    }

    public static Specification<VendorBill> billedFrom(LocalDate from) {
        return (root, query, cb) -> from == null ? null : cb.greaterThanOrEqualTo(root.get("billDate"), from);
    }

    public static Specification<VendorBill> billedTo(LocalDate to) {
        return (root, query, cb) -> to == null ? null : cb.lessThanOrEqualTo(root.get("billDate"), to);
    }

    public static Specification<VendorBill> overdue(boolean only, LocalDate today) {
        return (root, query, cb) -> !only ? null : cb.and(
                root.get("status").in(EVendorBillStatus.UNPAID, EVendorBillStatus.PARTIALLY_PAID),
                cb.lessThan(root.get("dueDate"), today));
    }
}
