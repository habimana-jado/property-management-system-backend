package rw.afriteck.pms.payment.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.afriteck.pms.common.enums.EPayableType;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.tenant.TenantContext;
import rw.afriteck.pms.payment.dtos.PaymentResult;
import rw.afriteck.pms.payment.dtos.ProcessPaymentRequest;
import rw.afriteck.pms.payment.enums.EPaymentStatus;
import rw.afriteck.pms.payment.mapper.PaymentMapper;
import rw.afriteck.pms.payment.model.Payment;
import rw.afriteck.pms.payment.repository.PaymentRepo;

import rw.afriteck.pms.payment.dtos.PaymentRecord;
import rw.afriteck.pms.payment.dtos.PaymentTotal;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PaymentService implements rw.afriteck.pms.payment.service.PaymentService {

    private final PaymentRepo paymentRepo;
    private final PaymentMapper paymentMapper;

    @Override
    @Transactional
    public PaymentResult processPayment(ProcessPaymentRequest paymentRequest) {
        TenantContext.require(); // payments always belong to a hotel

        if (paymentRequest.amount() == null || paymentRequest.amount().signum() <= 0) {
            throw new BusinessRuleViolationException("INVALID_AMOUNT", "Payment amount must be greater than zero");
        }
        if (paymentRequest.amountOwed() == null) {
            throw new BusinessRuleViolationException("INVALID_AMOUNT_OWED", "Amount owed is required");
        }

        BigDecimal alreadyPaid = paymentRepo.sumActiveAmountByPayableId(paymentRequest.payableId(), paymentRequest.payableType());
        BigDecimal remainingBalance = paymentRequest.amountOwed().subtract(alreadyPaid);

        if (paymentRequest.amount().compareTo(remainingBalance) > 0) {
            throw new BusinessRuleViolationException("OVERPAYMENT", "Payment exceeds remaining balance");
        }

        Payment payment = new Payment();
        payment.setPayableId(paymentRequest.payableId());
        payment.setPayableType(paymentRequest.payableType());
        payment.setAmount(paymentRequest.amount());
        payment.setMethod(paymentRequest.method());
        payment.setStatus(EPaymentStatus.COMPLETED);
        payment.setPaidAt(Instant.now());
        payment.setReference(paymentRequest.reference());
        paymentRepo.save(payment);

        BigDecimal newTotalPaid = alreadyPaid.add(paymentRequest.amount());
        boolean fullySettled = newTotalPaid.compareTo(paymentRequest.amountOwed()) == 0;
        BigDecimal remaining = paymentRequest.amountOwed().subtract(newTotalPaid);

        return new PaymentResult(fullySettled, remaining, payment.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentTotal> totalsBetween(EPayableType payableType, Instant from, Instant to) {
        return paymentRepo.totalsBetween(payableType, from, to);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentRecord> listPayments(UUID payableId, EPayableType payableType) {
        return paymentRepo.findByPayableIdAndPayableTypeOrderByPaidAtAsc(payableId, payableType).stream()
                .map(p -> new PaymentRecord(p.getId(), p.getAmount(), p.getMethod(), p.getStatus(), p.getPaidAt(), p.getReference()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, List<PaymentRecord>> listPayments(Collection<UUID> payableIds, EPayableType payableType) {
        if (payableIds == null || payableIds.isEmpty()) {
            return Map.of();
        }
        return paymentRepo.findByPayableIdInAndPayableTypeOrderByPaidAtAsc(payableIds, payableType).stream()
                .collect(Collectors.groupingBy(Payment::getPayableId, Collectors.mapping(
                        p -> new PaymentRecord(p.getId(), p.getAmount(), p.getMethod(), p.getStatus(), p.getPaidAt(), p.getReference()),
                        Collectors.toList())));
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal sumPaidAmount(UUID payableId, EPayableType payableType) {
        return paymentRepo.sumActiveAmountByPayableId(payableId, payableType);
    }
}
