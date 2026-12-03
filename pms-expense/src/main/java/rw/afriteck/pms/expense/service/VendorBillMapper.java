package rw.afriteck.pms.expense.service;

import org.springframework.stereotype.Component;
import rw.afriteck.pms.expense.dtos.VendorBillLineResponse;
import rw.afriteck.pms.expense.dtos.VendorBillResponse;
import rw.afriteck.pms.expense.dtos.VendorBillSummaryResponse;
import rw.afriteck.pms.expense.dtos.VendorPaymentResponse;
import rw.afriteck.pms.expense.model.VendorBill;
import rw.afriteck.pms.expense.model.VendorBillLine;
import rw.afriteck.pms.expense.model.VendorPayment;

import java.time.LocalDate;
import java.util.List;

@Component
public class VendorBillMapper {

    public VendorBillResponse toResponse(VendorBill bill, List<VendorPayment> payments, LocalDate today) {
        return new VendorBillResponse(
                bill.getId(), bill.getVendor().getId(), bill.getVendor().getName(), bill.getBranchId(),
                bill.getVendorInvoiceNo(), bill.getBillDate(), bill.getDueDate(), bill.getStatus(),
                bill.isOverdue(today), bill.getSubtotal(), bill.getTaxAmount(), bill.getTotalAmount(),
                bill.getAmountPaid(), bill.balance(), bill.getNotes(), bill.getStockDocumentId(),
                bill.getCancelReason(),
                bill.getLines().stream().map(this::toLine).toList(),
                payments.stream().map(this::toPayment).toList());
    }

    public VendorBillSummaryResponse toSummary(VendorBill bill, LocalDate today) {
        return new VendorBillSummaryResponse(
                bill.getId(), bill.getVendor().getId(), bill.getVendor().getName(), bill.getBranchId(),
                bill.getVendorInvoiceNo(), bill.getBillDate(), bill.getDueDate(), bill.getStatus(),
                bill.isOverdue(today), bill.getTotalAmount(), bill.getAmountPaid(), bill.balance());
    }

    private VendorBillLineResponse toLine(VendorBillLine line) {
        return new VendorBillLineResponse(
                line.getId(), line.getLineNo(), line.getDescription(), line.getCategory().getId(),
                line.getCategory().getName(), line.getCategory().getKind(), line.getQuantity(),
                line.getUnitPrice(), line.getLineTotal());
    }

    private VendorPaymentResponse toPayment(VendorPayment payment) {
        return new VendorPaymentResponse(
                payment.getId(), payment.getAmount(), payment.getMethod(), payment.getPaidOn(),
                payment.getReference(), payment.getStatus(), payment.getVoidReason());
    }
}
