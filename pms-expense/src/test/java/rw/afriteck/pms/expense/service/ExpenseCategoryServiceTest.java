package rw.afriteck.pms.expense.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.exception.DuplicateResourceException;
import rw.afriteck.pms.common.exception.ForbiddenException;
import rw.afriteck.pms.common.tenant.TenantContext;
import rw.afriteck.pms.expense.dtos.ExpenseCategoryRequest;
import rw.afriteck.pms.expense.enums.EExpenseKind;
import rw.afriteck.pms.expense.model.ExpenseCategory;
import rw.afriteck.pms.expense.repository.ExpenseCategoryRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExpenseCategoryServiceTest {

    @Mock ExpenseCategoryRepository categoryRepo;
    @InjectMocks ExpenseCategoryService service;

    @BeforeEach
    void setUp() {
        TenantContext.set(UUID.randomUUID());
        lenient().when(categoryRepo.save(any(ExpenseCategory.class))).thenAnswer(inv -> {
            ExpenseCategory c = inv.getArgument(0);
            if (c.getId() == null) {
                c.setId(UUID.randomUUID());
            }
            return c;
        });
    }

    @AfterEach
    void cleanUp() {
        TenantContext.clear();
    }

    private ExpenseCategory category(String name, EExpenseKind kind) {
        ExpenseCategory c = new ExpenseCategory();
        c.setId(UUID.randomUUID());
        c.setName(name);
        c.setKind(kind);
        return c;
    }

    @Test
    void theFirstListCreatesTheDefaultCategories() {
        when(categoryRepo.count()).thenReturn(0L);
        when(categoryRepo.findByStatusOrderByNameAsc(ERecordStatus.ACTIVE)).thenReturn(List.of());

        service.list(true);

        ArgumentCaptor<ExpenseCategory> saved = ArgumentCaptor.forClass(ExpenseCategory.class);
        verify(categoryRepo, times(10)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(ExpenseCategory::getName).contains(
                "Stock purchases", "Transport and delivery", "Electricity", "Water", "Rent", "Salaries and wages", "Other");
        // what it costs to get stock in is separate from the cost of running the place
        assertThat(saved.getAllValues()).filteredOn(c -> c.getKind() == EExpenseKind.COST_OF_GOODS)
                .extracting(ExpenseCategory::getName).containsExactlyInAnyOrder("Stock purchases", "Transport and delivery");
    }

    @Test
    void categoriesThatAlreadyExistAreNotSeededAgain() {
        when(categoryRepo.count()).thenReturn(3L);
        when(categoryRepo.findByStatusOrderByNameAsc(ERecordStatus.ACTIVE)).thenReturn(List.of());

        service.list(true);

        verify(categoryRepo, never()).save(any());
    }

    @Test
    void activeOnlyChoosesTheQuery() {
        when(categoryRepo.count()).thenReturn(1L);
        ExpenseCategory active = category("Rent", EExpenseKind.OPERATING);
        ExpenseCategory retired = category("Old", EExpenseKind.OPERATING);
        retired.setStatus(ERecordStatus.INACTIVE);
        when(categoryRepo.findByStatusOrderByNameAsc(ERecordStatus.ACTIVE)).thenReturn(List.of(active));
        when(categoryRepo.findAllByOrderByNameAsc()).thenReturn(List.of(active, retired));

        assertThat(service.list(true)).hasSize(1);
        assertThat(service.list(false)).hasSize(2);
    }

    @Test
    void listingNeedsAHotel() {
        TenantContext.clear();

        assertThatThrownBy(() -> service.list(true)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void createRefusesADuplicateNameIgnoringCase() {
        when(categoryRepo.findByNameIgnoreCase("rent")).thenReturn(Optional.of(category("Rent", EExpenseKind.OPERATING)));

        assertThatThrownBy(() -> service.create(new ExpenseCategoryRequest("rent", EExpenseKind.OPERATING)))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void aCategoryMayKeepItsOwnNameWhileChangingKind() {
        ExpenseCategory existing = category("Freight", EExpenseKind.OPERATING);
        when(categoryRepo.findById(existing.getId())).thenReturn(Optional.of(existing));
        when(categoryRepo.findByNameIgnoreCase("Freight")).thenReturn(Optional.of(existing));

        var updated = service.update(existing.getId(), new ExpenseCategoryRequest("Freight", EExpenseKind.COST_OF_GOODS));

        assertThat(updated.kind()).isEqualTo(EExpenseKind.COST_OF_GOODS);
    }

    @Test
    void aCategoryCannotTakeAnotherCategorysName() {
        ExpenseCategory existing = category("Freight", EExpenseKind.OPERATING);
        when(categoryRepo.findById(existing.getId())).thenReturn(Optional.of(existing));
        when(categoryRepo.findByNameIgnoreCase("Rent")).thenReturn(Optional.of(category("Rent", EExpenseKind.OPERATING)));

        assertThatThrownBy(() -> service.update(existing.getId(), new ExpenseCategoryRequest("Rent", EExpenseKind.OPERATING)))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void deactivatingAndReactivatingFlipsTheStatus() {
        ExpenseCategory existing = category("Freight", EExpenseKind.OPERATING);
        when(categoryRepo.findById(existing.getId())).thenReturn(Optional.of(existing));

        assertThat(service.deactivate(existing.getId()).status()).isEqualTo(ERecordStatus.INACTIVE);
        assertThat(service.activate(existing.getId()).status()).isEqualTo(ERecordStatus.ACTIVE);
    }
}
