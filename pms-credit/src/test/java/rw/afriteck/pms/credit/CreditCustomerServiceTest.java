package rw.afriteck.pms.credit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import rw.afriteck.pms.common.exception.ResourceNotFoundException;
import rw.afriteck.pms.common.security.CurrentUserService;
import rw.afriteck.pms.credit.dtos.CreditCustomerResponse;
import rw.afriteck.pms.credit.dtos.UpdateCreditCustomerRequest;
import rw.afriteck.pms.credit.entity.CreditCustomer;
import rw.afriteck.pms.credit.repository.CreditCustomerRepository;
import rw.afriteck.pms.credit.repository.ReceivableRepository;
import rw.afriteck.pms.credit.service.CreditCustomerService;
import rw.afriteck.pms.credit.utils.PhoneNumberNormalizer;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreditCustomerServiceTest {

    @Mock CreditCustomerRepository customerRepository;
    @Mock ReceivableRepository receivableRepository;
    @Mock PhoneNumberNormalizer phoneNormalizer;
    @Mock CurrentUserService currentUserService;
    @InjectMocks CreditCustomerService service;

    private final UUID hotel = UUID.randomUUID();
    private final Pageable page = PageRequest.of(0, 20);

    @Test
    void updateChangesNameLimitAndAllowedFlag() {
        CreditCustomer c = CreditTestData.customer(hotel, "1000.00");
        when(customerRepository.findByIdForUpdate(c.getId())).thenReturn(Optional.of(c));
        when(receivableRepository.sumOutstandingByCustomer(eq(c.getId()), anyList())).thenReturn(new BigDecimal("300.00"));

        CreditCustomerResponse r = service.update(c.getId(),
                new UpdateCreditCustomerRequest("  New Name ", new BigDecimal("5000.00"), true));

        assertThat(r.fullName()).isEqualTo("New Name");
        assertThat(r.creditLimit()).isEqualByComparingTo("5000.00");
        assertThat(r.creditAllowed()).isTrue();
        assertThat(r.availableCredit()).isEqualByComparingTo("4700.00");
    }

    @Test
    void aZeroLimitAlwaysMeansCreditIsNotAllowed() {
        CreditCustomer c = CreditTestData.customer(hotel, "1000.00");
        when(customerRepository.findByIdForUpdate(c.getId())).thenReturn(Optional.of(c));
        when(receivableRepository.sumOutstandingByCustomer(eq(c.getId()), anyList())).thenReturn(BigDecimal.ZERO);

        CreditCustomerResponse r = service.update(c.getId(),
                new UpdateCreditCustomerRequest("Test Customer", BigDecimal.ZERO, true));

        assertThat(r.creditAllowed()).isFalse();
    }

    @Test
    void aLimitBelowTheCurrentDebtIsAcceptedAndLeavesNothingAvailable() {
        CreditCustomer c = CreditTestData.customer(hotel, "1000.00");
        when(customerRepository.findByIdForUpdate(c.getId())).thenReturn(Optional.of(c));
        when(receivableRepository.sumOutstandingByCustomer(eq(c.getId()), anyList())).thenReturn(new BigDecimal("800.00"));

        CreditCustomerResponse r = service.update(c.getId(),
                new UpdateCreditCustomerRequest("Test Customer", new BigDecimal("500.00"), true));

        assertThat(r.availableCredit()).isEqualByComparingTo("0.00");
    }

    @Test
    void updatingAnUnknownCustomerIsNotFound() {
        UUID id = UUID.randomUUID();
        when(customerRepository.findByIdForUpdate(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(id, new UpdateCreditCustomerRequest("X", BigDecimal.ONE, true)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void searchWithoutTextListsEveryCustomerByName() {
        CreditCustomer c = CreditTestData.customer(hotel, "100.00");
        when(customerRepository.findAllByOrderByFullNameAsc(page)).thenReturn(new PageImpl<>(List.of(c), page, 1));
        when(receivableRepository.sumOutstandingByCustomer(eq(c.getId()), anyList())).thenReturn(BigDecimal.ZERO);

        Page<CreditCustomerResponse> result = service.search("  ", page);

        assertThat(result.getContent()).hasSize(1);
    }

    @Test
    void searchMatchesNameInLowerCaseAndPhoneWithoutTheLeadingZero() {
        when(customerRepository.search(any(), any(), eq(page))).thenReturn(Page.empty(page));

        service.search("0788 123 456", page);

        ArgumentCaptor<String> name = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> phone = ArgumentCaptor.forClass(String.class);
        verify(customerRepository).search(name.capture(), phone.capture(), eq(page));
        assertThat(name.getValue()).isEqualTo("%0788 123 456%");
        assertThat(phone.getValue()).isEqualTo("%788123456%");
    }

    @Test
    void aNameOnlySearchCannotMatchAPhoneNumber() {
        when(customerRepository.search(any(), any(), eq(page))).thenReturn(Page.empty(page));

        service.search("Mary", page);

        ArgumentCaptor<String> name = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> phone = ArgumentCaptor.forClass(String.class);
        verify(customerRepository).search(name.capture(), phone.capture(), eq(page));
        assertThat(name.getValue()).isEqualTo("%mary%");
        assertThat(phone.getValue()).isEqualTo("no-phone-match");
    }
}
