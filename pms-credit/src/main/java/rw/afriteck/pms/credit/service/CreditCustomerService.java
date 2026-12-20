package rw.afriteck.pms.credit.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.exception.ResourceNotFoundException;
import rw.afriteck.pms.common.security.CurrentUserService;
import rw.afriteck.pms.common.tenant.TenantContext;
import rw.afriteck.pms.credit.dtos.CreateCreditCustomerRequest;
import rw.afriteck.pms.credit.dtos.CreditCustomerResponse;
import rw.afriteck.pms.credit.dtos.UpdateCreditCustomerRequest;
import rw.afriteck.pms.credit.entity.CreditCustomer;
import rw.afriteck.pms.credit.enums.EReceivableStatus;
import rw.afriteck.pms.credit.repository.CreditCustomerRepository;
import rw.afriteck.pms.credit.repository.ReceivableRepository;
import rw.afriteck.pms.credit.utils.PhoneNumberNormalizer;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CreditCustomerService {

    private static final List<EReceivableStatus> ACTIVE =
            List.of(EReceivableStatus.OUTSTANDING, EReceivableStatus.PARTIALLY_SETTLED);

    private final CreditCustomerRepository customerRepository;
    private final ReceivableRepository receivableRepository;
    private final PhoneNumberNormalizer phoneNormalizer;
    private final CurrentUserService currentUserService;

    @Transactional
    public CreditCustomerResponse create(CreateCreditCustomerRequest request) {
        TenantContext.require();
        String phone = phoneNormalizer.normalize(request.phoneNumber());

        if (customerRepository.existsByPhoneNumber(phone)) {
            throw new BusinessRuleViolationException("DUPLICATE_PHONE", "A customer with this phone number already exists");
        }

        CreditCustomer customer = new CreditCustomer();
        customer.setFullName(request.fullName().trim());
        customer.setPhoneNumber(phone);
        customer.setCreditLimit(request.creditLimit());
        customer.setCreditAllowed(request.creditLimit().signum() > 0);
        customerRepository.save(customer);   // Hibernate fills hotel_id from the tenant

        return toResponse(customer);
    }

    @Transactional(readOnly = true)
    public CreditCustomerResponse findByPhone(String rawPhone) {
        CreditCustomer customer = customerRepository.findByPhoneNumber(phoneNormalizer.normalize(rawPhone))
                .orElseThrow(() -> new ResourceNotFoundException("Customer", rawPhone));
        return toResponse(customer);
    }

    /** Customers of the hotel, by name (case-insensitive) or phone number (any usual way of typing it); no text lists all. */
    @Transactional(readOnly = true)
    public Page<CreditCustomerResponse> search(String text, Pageable pageable) {
        String q = text == null ? "" : text.trim();
        Page<CreditCustomer> page;
        if (q.isEmpty()) {
            page = customerRepository.findAllByOrderByFullNameAsc(pageable);
        } else {
            String digits = q.replaceAll("\\D", "");
            if (digits.startsWith("00")) digits = digits.substring(2);
            else if (digits.startsWith("0")) digits = digits.substring(1);
            // stored numbers start with "+"; a pattern that can never match keeps a name-only search from hitting phones
            String phone = digits.length() >= 3 ? "%" + digits + "%" : "no-phone-match";
            page = customerRepository.search("%" + q.toLowerCase() + "%", phone, pageable);
        }
        return page.map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public CreditCustomerResponse get(UUID customerId) {
        return toResponse(customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", customerId)));
    }

    /**
     * Changes name, limit and whether credit is allowed. A limit below the current debt is allowed (it only blocks
     * new credit). A limit of zero always means credit is not allowed. Re-allowing a customer whose debt was
     * written off is a decision for the people holding CREDIT_CUSTOMER_MANAGE.
     */
    @Transactional
    public CreditCustomerResponse update(UUID customerId, UpdateCreditCustomerRequest request) {
        CreditCustomer customer = customerRepository.findByIdForUpdate(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", customerId));
        customer.setFullName(request.fullName().trim());
        customer.setCreditLimit(request.creditLimit());
        customer.setCreditAllowed(request.creditAllowed() && request.creditLimit().signum() > 0);
        return toResponse(customer);
    }

    private CreditCustomerResponse toResponse(CreditCustomer c) {
        BigDecimal outstanding = receivableRepository.sumOutstandingByCustomer(c.getId(), ACTIVE);
        BigDecimal available = c.getCreditLimit().subtract(outstanding).max(BigDecimal.ZERO);
        return new CreditCustomerResponse(c.getId(), c.getFullName(), c.getPhoneNumber(),
                c.isCreditAllowed(), c.getCreditLimit(), outstanding, available);
    }
}
