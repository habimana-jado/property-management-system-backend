package rw.afriteck.pms.expense.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.exception.DuplicateResourceException;
import rw.afriteck.pms.common.exception.ForbiddenException;
import rw.afriteck.pms.common.exception.ResourceNotFoundException;
import rw.afriteck.pms.common.tenant.TenantContext;
import rw.afriteck.pms.expense.dtos.CreateVendorRequest;
import rw.afriteck.pms.expense.dtos.VendorResponse;
import rw.afriteck.pms.expense.model.Vendor;
import rw.afriteck.pms.expense.repository.VendorRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VendorServiceTest {

    @Mock VendorRepository vendorRepo;
    @InjectMocks VendorService service;

    @BeforeEach
    void setUp() {
        TenantContext.set(UUID.randomUUID());
        lenient().when(vendorRepo.save(any(Vendor.class))).thenAnswer(inv -> {
            Vendor v = inv.getArgument(0);
            if (v.getId() == null) {
                v.setId(UUID.randomUUID());
            }
            return v;
        });
    }

    @AfterEach
    void cleanUp() {
        TenantContext.clear();
    }

    private Vendor vendor(String name) {
        Vendor v = new Vendor();
        v.setId(UUID.randomUUID());
        v.setName(name);
        return v;
    }

    private CreateVendorRequest request(String name) {
        return new CreateVendorRequest(name, "  0788000000 ", "owner@farm.test", "TIN-1", "Road 1", "   ");
    }

    @Test
    void createStoresTrimmedValuesAndTurnsBlanksIntoNull() {
        VendorResponse created = service.create(request("  Fresh Farms  "));

        ArgumentCaptor<Vendor> saved = ArgumentCaptor.forClass(Vendor.class);
        verify(vendorRepo).save(saved.capture());
        assertThat(saved.getValue().getName()).isEqualTo("Fresh Farms");
        assertThat(saved.getValue().getPhone()).isEqualTo("0788000000");
        assertThat(saved.getValue().getNotes()).isNull();                 // blank notes are not stored
        assertThat(created.status()).isEqualTo(ERecordStatus.ACTIVE);
    }

    @Test
    void createRefusesADuplicateNameWhateverTheCapitalization() {
        when(vendorRepo.existsByNameIgnoreCase("Fresh Farms")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request("Fresh Farms"))).isInstanceOf(DuplicateResourceException.class);

        verify(vendorRepo, never()).save(any());
    }

    @Test
    void createNeedsAHotel() {
        TenantContext.clear();

        assertThatThrownBy(() -> service.create(request("Fresh Farms"))).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void aVendorMayKeepItsOwnNameWhenUpdated() {
        Vendor existing = vendor("Fresh Farms");
        when(vendorRepo.findById(existing.getId())).thenReturn(Optional.of(existing));
        when(vendorRepo.findByNameIgnoreCase("Fresh Farms")).thenReturn(Optional.of(existing));

        VendorResponse updated = service.update(existing.getId(), request("Fresh Farms"));

        assertThat(updated.email()).isEqualTo("owner@farm.test");
    }

    @Test
    void aVendorCannotTakeAnotherVendorsName() {
        Vendor existing = vendor("Green Valley");
        Vendor other = vendor("Fresh Farms");
        when(vendorRepo.findById(existing.getId())).thenReturn(Optional.of(existing));
        when(vendorRepo.findByNameIgnoreCase("Fresh Farms")).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> service.update(existing.getId(), request("Fresh Farms")))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void updatingAnUnknownVendorIsNotFound() {
        UUID missing = UUID.randomUUID();
        when(vendorRepo.findById(missing)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(missing, request("Fresh Farms")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deactivatingAndReactivatingFlipsTheStatus() {
        Vendor existing = vendor("Fresh Farms");
        when(vendorRepo.findById(existing.getId())).thenReturn(Optional.of(existing));

        assertThat(service.deactivate(existing.getId()).status()).isEqualTo(ERecordStatus.INACTIVE);
        assertThat(service.activate(existing.getId()).status()).isEqualTo(ERecordStatus.ACTIVE);
    }

    @Test
    void searchingWithNoTermAsksForEveryActiveVendor() {
        when(vendorRepo.findTop20ByStatusAndNameContainingIgnoreCaseOrderByNameAsc(ERecordStatus.ACTIVE, ""))
                .thenReturn(List.of(vendor("Fresh Farms")));

        assertThat(service.search(null)).hasSize(1);
    }

    @Test
    void searchTrimsTheTerm() {
        when(vendorRepo.findTop20ByStatusAndNameContainingIgnoreCaseOrderByNameAsc(ERecordStatus.ACTIVE, "farm"))
                .thenReturn(List.of(vendor("Fresh Farms")));

        assertThat(service.search("  farm ")).extracting(VendorResponse::name).containsExactly("Fresh Farms");
    }

    @Test
    void theListOnlyShowsActiveVendors() {
        when(vendorRepo.findByStatus(eq(ERecordStatus.ACTIVE), any()))
                .thenReturn(new PageImpl<>(List.of(vendor("Fresh Farms"))));

        assertThat(service.list(PageRequest.of(0, 10)).getContent()).hasSize(1);
    }
}
