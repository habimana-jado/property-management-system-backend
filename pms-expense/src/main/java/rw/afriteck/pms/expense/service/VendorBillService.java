package rw.afriteck.pms.expense.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.exception.DuplicateResourceException;
import rw.afriteck.pms.common.exception.ForbiddenException;
import rw.afriteck.pms.common.exception.ResourceNotFoundException;
import rw.afriteck.pms.common.security.BranchAccessGuard;
import rw.afriteck.pms.common.tenant.HotelDirectory;
import rw.afriteck.pms.common.tenant.TenantContext;
import rw.afriteck.pms.expense.dtos.BillFilter;
import rw.afriteck.pms.expense.dtos.CreateVendorBillRequest;
import rw.afriteck.pms.expense.dtos.RecordVendorPaymentRequest;
import rw.afriteck.pms.expense.dtos.VendorBillLineRequest;
import rw.afriteck.pms.expense.dtos.VendorBillResponse;
import rw.afriteck.pms.expense.dtos.VendorBillSummaryResponse;
import rw.afriteck.pms.expense.enums.EVendorBillStatus;
import rw.afriteck.pms.expense.enums.EVendorPaymentStatus;
import rw.afriteck.pms.expense.model.ExpenseCategory;
import rw.afriteck.pms.expense.model.Vendor;
import rw.afriteck.pms.expense.model.VendorBill;
import rw.afriteck.pms.expense.model.VendorBillLine;
import rw.afriteck.pms.expense.model.VendorPayment;
import rw.afriteck.pms.expense.repository.ExpenseCategoryRepository;
import rw.afriteck.pms.expense.repository.VendorBillRepository;
import rw.afriteck.pms.expense.repository.VendorBillSpecs;
import rw.afriteck.pms.expense.repository.VendorPaymentRepository;
import rw.afriteck.pms.expense.repository.VendorRepository;
import rw.afriteck.pms.expense.security.ExpensePermissions;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class VendorBillService {

    private final VendorBillRepository billRepo;
    private final VendorPaymentRepository paymentRepo;
    private final VendorRepository vendorRepo;
    private final ExpenseCategoryRepository categoryRepo;
    private final BranchAccessGuard branchGuard;
    private final HotelDirectory hotelDirectory;
    private final VendorBillMapper mapper;

    // ------------------------------------------------------------------ record a bill

    @Transactional
    public VendorBillResponse create(CreateVendorBillRequest request) {
        UUID hotelId = TenantContext.require();
        if (request.payNow() != null) {
            // checked first: recording a bill and paying it are separate permissions
            requireAuthority(ExpensePermissions.Code.PAYMENT_RECORD);
        }

        Vendor vendor = vendorRepo.findById(request.vendorId())
                .orElseThrow(() -> new ResourceNotFoundException("Vendor", request.vendorId()));
        if (vendor.getStatus() != ERecordStatus.ACTIVE) {
            throw new BusinessRuleViolationException("VENDOR_INACTIVE", "This vendor is inactive");
        }

        UUID branchId = resolveBranch(request.branchId(), hotelId);

        if (request.dueDate() != null && request.dueDate().isBefore(request.billDate())) {
            throw new BusinessRuleViolationException("INVALID_DUE_DATE", "The due date cannot be before the bill date");
        }

        String invoiceNo = request.vendorInvoiceNo() == null || request.vendorInvoiceNo().isBlank()
                ? null : request.vendorInvoiceNo().trim();
        if (invoiceNo != null && billRepo.existsByVendorIdAndVendorInvoiceNoAndStatusNot(
                vendor.getId(), invoiceNo, EVendorBillStatus.CANCELLED)) {
            throw new DuplicateResourceException("This vendor invoice number is already recorded: " + invoiceNo);
        }

        Map<UUID, ExpenseCategory> categories = loadActiveCategories(request.lines());

        VendorBill bill = new VendorBill();
        bill.setVendor(vendor);
        bill.setBranchId(branchId);
        bill.setVendorInvoiceNo(invoiceNo);
        bill.setBillDate(request.billDate());
        bill.setDueDate(request.dueDate());
        bill.setNotes(request.notes() == null || request.notes().isBlank() ? null : request.notes().trim());
        bill.setStockDocumentId(request.stockDocumentId());

        BigDecimal subtotal = BigDecimal.ZERO;
        int lineNo = 1;
        for (VendorBillLineRequest lineRequest : request.lines()) {
            VendorBillLine line = new VendorBillLine();
            line.setLineNo(lineNo++);
            line.setCategory(categories.get(lineRequest.categoryId()));
            line.setDescription(lineRequest.description().trim());
            line.setQuantity(lineRequest.quantity());
            line.setUnitPrice(lineRequest.unitPrice());
            line.setLineTotal(lineRequest.quantity().multiply(lineRequest.unitPrice()).setScale(2, RoundingMode.HALF_UP));
            bill.addLine(line);
            subtotal = subtotal.add(line.getLineTotal());
        }
        BigDecimal tax = request.taxAmount() == null
                ? BigDecimal.ZERO.setScale(2) : request.taxAmount().setScale(2, RoundingMode.HALF_UP);
        bill.setSubtotal(subtotal);
        bill.setTaxAmount(tax);
        bill.setTotalAmount(subtotal.add(tax));
        if (bill.getTotalAmount().signum() <= 0) {
            throw new BusinessRuleViolationException("INVALID_TOTAL", "The bill total must be greater than zero");
        }

        billRepo.save(bill);

        if (request.payNow() != null) {
            applyPayment(bill, request.payNow());
        }
        return respond(bill);
    }

    // ------------------------------------------------------------------ payments

    @Transactional
    public VendorBillResponse recordPayment(UUID billId, RecordVendorPaymentRequest request) {
        VendorBill bill = lockAndGuard(billId);
        applyPayment(bill, request);
        return respond(bill);
    }

    /** For a payment entered by mistake. The bill goes back to unpaid or part paid. */
    @Transactional
    public VendorBillResponse voidPayment(UUID billId, UUID paymentId, String reason) {
        VendorBill bill = lockAndGuard(billId);
        if (bill.getStatus() == EVendorBillStatus.CANCELLED) {
            throw new BusinessRuleViolationException("BILL_CANCELLED", "The bill is cancelled");
        }
        VendorPayment payment = paymentRepo.findById(paymentId)
                .filter(p -> p.getBill().getId().equals(billId))
                .orElseThrow(() -> new ResourceNotFoundException("Vendor payment", paymentId));
        if (payment.getStatus() != EVendorPaymentStatus.COMPLETED) {
            throw new BusinessRuleViolationException("ALREADY_VOIDED", "This payment is already voided");
        }

        payment.setStatus(EVendorPaymentStatus.VOIDED);
        payment.setVoidReason(reason.trim());
        payment.setVoidedAt(Instant.now());

        BigDecimal stillPaid = paymentsOf(bill).stream()
                .filter(p -> p.getStatus() == EVendorPaymentStatus.COMPLETED)
                .map(VendorPayment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        bill.setAmountPaid(stillPaid);
        refreshStatus(bill);
        return respond(bill);
    }

    // ------------------------------------------------------------------ cancel

    /** Corrections are "cancel and enter again". A bill with payments must have them voided first. */
    @Transactional
    public VendorBillResponse cancel(UUID billId, String reason) {
        VendorBill bill = lockAndGuard(billId);
        if (bill.getStatus() != EVendorBillStatus.UNPAID || bill.getAmountPaid().signum() != 0) {
            throw new BusinessRuleViolationException("BILL_HAS_PAYMENTS",
                    "Only an unpaid bill can be cancelled. Void its payments first");
        }
        bill.setStatus(EVendorBillStatus.CANCELLED);
        bill.setCancelReason(reason.trim());
        bill.setCancelledAt(Instant.now());
        return respond(bill);
    }

    // ------------------------------------------------------------------ read

    @Transactional(readOnly = true)
    public VendorBillResponse get(UUID billId) {
        VendorBill bill = billRepo.findById(billId)
                .orElseThrow(() -> new ResourceNotFoundException("Vendor bill", billId));
        branchGuard.requireAccessTo(bill.getBranchId());
        return respond(bill);
    }

    @Transactional(readOnly = true)
    public Page<VendorBillSummaryResponse> list(BillFilter filter, Pageable pageable) {
        LocalDate today = LocalDate.now();
        Specification<VendorBill> spec = (root, query, cb) -> cb.conjunction();
        spec = spec.and(VendorBillSpecs.status(filter.status()))
                .and(VendorBillSpecs.vendor(filter.vendorId()))
                .and(VendorBillSpecs.billedFrom(filter.from()))
                .and(VendorBillSpecs.billedTo(filter.to()))
                .and(VendorBillSpecs.overdue(filter.overdueOnly(), today));

        // staff assigned to a branch only ever see their own branch's bills
        UUID restricted = branchGuard.restrictedBranchId().orElse(null);
        spec = spec.and(VendorBillSpecs.branch(restricted != null ? restricted : filter.branchId()));

        return billRepo.findAll(spec, pageable).map(bill -> mapper.toSummary(bill, today));
    }

    // ------------------------------------------------------------------ internals

    private VendorBill lockAndGuard(UUID billId) {
        VendorBill bill = billRepo.findByIdForUpdate(billId)
                .orElseThrow(() -> new ResourceNotFoundException("Vendor bill", billId));
        branchGuard.requireAccessTo(bill.getBranchId());
        return bill;
    }

    private void applyPayment(VendorBill bill, RecordVendorPaymentRequest request) {
        if (!bill.isOpen()) {
            throw new BusinessRuleViolationException("BILL_NOT_PAYABLE",
                    "Only an unpaid or part-paid bill can take a payment");
        }
        BigDecimal amount = request.amount().setScale(2, RoundingMode.HALF_UP);
        if (amount.compareTo(bill.balance()) > 0) {
            throw new BusinessRuleViolationException("OVERPAYMENT",
                    "The payment exceeds the balance of " + bill.balance());
        }
        LocalDate paidOn = request.paidOn() != null ? request.paidOn() : LocalDate.now();
        if (paidOn.isAfter(LocalDate.now())) {
            throw new BusinessRuleViolationException("INVALID_PAYMENT_DATE", "A payment cannot be dated in the future");
        }

        VendorPayment payment = new VendorPayment();
        payment.setBill(bill);
        payment.setAmount(amount);
        payment.setMethod(request.method());
        payment.setPaidOn(paidOn);
        payment.setReference(request.reference() == null || request.reference().isBlank()
                ? null : request.reference().trim());
        payment.setStatus(EVendorPaymentStatus.COMPLETED);
        paymentRepo.save(payment);

        bill.setAmountPaid(bill.getAmountPaid().add(amount));
        refreshStatus(bill);
    }

    private static void refreshStatus(VendorBill bill) {
        if (bill.getStatus() == EVendorBillStatus.CANCELLED) {
            return;
        }
        if (bill.getAmountPaid().signum() == 0) {
            bill.setStatus(EVendorBillStatus.UNPAID);
        } else if (bill.getAmountPaid().compareTo(bill.getTotalAmount()) >= 0) {
            bill.setStatus(EVendorBillStatus.PAID);
        } else {
            bill.setStatus(EVendorBillStatus.PARTIALLY_PAID);
        }
    }

    /** A bill with no branch of its own belongs to the whole hotel. A branch-assigned user records for their own branch. */
    private UUID resolveBranch(UUID requested, UUID hotelId) {
        UUID branchId = requested != null ? requested : branchGuard.restrictedBranchId().orElse(null);
        if (branchId != null && !hotelDirectory.branchBelongsToHotel(branchId, hotelId)) {
            throw new ResourceNotFoundException("Hotel Branch", branchId);
        }
        branchGuard.requireAccessTo(branchId);
        return branchId;
    }

    private Map<UUID, ExpenseCategory> loadActiveCategories(List<VendorBillLineRequest> lines) {
        Set<UUID> ids = lines.stream().map(VendorBillLineRequest::categoryId).collect(Collectors.toSet());
        Map<UUID, ExpenseCategory> found = new HashMap<>();
        categoryRepo.findAllById(ids).forEach(c -> found.put(c.getId(), c));
        if (found.size() != ids.size()) {
            throw new ResourceNotFoundException("Expense category", "one or more lines");
        }
        found.values().forEach(category -> {
            if (category.getStatus() != ERecordStatus.ACTIVE) {
                throw new BusinessRuleViolationException("CATEGORY_INACTIVE",
                        "The category '" + category.getName() + "' is inactive");
            }
        });
        return found;
    }

    private List<VendorPayment> paymentsOf(VendorBill bill) {
        return paymentRepo.findByBillIdOrderByCreatedAtAsc(bill.getId());
    }

    private VendorBillResponse respond(VendorBill bill) {
        return mapper.toResponse(bill, paymentsOf(bill), LocalDate.now());
    }

    private static void requireAuthority(String code) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean holds = authentication != null
                && authentication.getAuthorities().stream().anyMatch(a -> code.equals(a.getAuthority()));
        if (!holds) {
            throw new ForbiddenException("MISSING_PERMISSION", "Recording a payment needs the " + code + " permission");
        }
    }
}
