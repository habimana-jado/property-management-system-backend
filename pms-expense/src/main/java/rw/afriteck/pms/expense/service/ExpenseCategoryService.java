package rw.afriteck.pms.expense.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.exception.DuplicateResourceException;
import rw.afriteck.pms.common.exception.ResourceNotFoundException;
import rw.afriteck.pms.common.tenant.TenantContext;
import rw.afriteck.pms.expense.dtos.ExpenseCategoryRequest;
import rw.afriteck.pms.expense.dtos.ExpenseCategoryResponse;
import rw.afriteck.pms.expense.enums.EExpenseKind;
import rw.afriteck.pms.expense.model.ExpenseCategory;
import rw.afriteck.pms.expense.repository.ExpenseCategoryRepository;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ExpenseCategoryService {

    /** Created the first time a hotel looks at its categories, so onboarding does not have to know about this module. */
    private static final Map<String, EExpenseKind> DEFAULTS = new java.util.LinkedHashMap<>();
    static {
        DEFAULTS.put("Stock purchases", EExpenseKind.COST_OF_GOODS);
        DEFAULTS.put("Transport and delivery", EExpenseKind.COST_OF_GOODS);
        DEFAULTS.put("Electricity", EExpenseKind.OPERATING);
        DEFAULTS.put("Water", EExpenseKind.OPERATING);
        DEFAULTS.put("Gas and fuel", EExpenseKind.OPERATING);
        DEFAULTS.put("Rent", EExpenseKind.OPERATING);
        DEFAULTS.put("Salaries and wages", EExpenseKind.OPERATING);
        DEFAULTS.put("Repairs and maintenance", EExpenseKind.OPERATING);
        DEFAULTS.put("Marketing", EExpenseKind.OPERATING);
        DEFAULTS.put("Other", EExpenseKind.OPERATING);
    }

    private final ExpenseCategoryRepository categoryRepo;

    @Transactional
    public List<ExpenseCategoryResponse> list(boolean activeOnly) {
        TenantContext.require();
        if (categoryRepo.count() == 0) {
            DEFAULTS.forEach((name, kind) -> {
                ExpenseCategory category = new ExpenseCategory();
                category.setName(name);
                category.setKind(kind);
                categoryRepo.save(category);
            });
        }
        List<ExpenseCategory> categories = activeOnly
                ? categoryRepo.findByStatusOrderByNameAsc(ERecordStatus.ACTIVE)
                : categoryRepo.findAllByOrderByNameAsc();
        return categories.stream().map(ExpenseCategoryService::toResponse).toList();
    }

    @Transactional
    public ExpenseCategoryResponse create(ExpenseCategoryRequest request) {
        TenantContext.require();
        String name = request.name().trim();
        if (categoryRepo.findByNameIgnoreCase(name).isPresent()) {
            throw new DuplicateResourceException("A category with this name already exists: " + name);
        }
        ExpenseCategory category = new ExpenseCategory();
        category.setName(name);
        category.setKind(request.kind());
        return toResponse(categoryRepo.save(category));
    }

    @Transactional
    public ExpenseCategoryResponse update(UUID id, ExpenseCategoryRequest request) {
        ExpenseCategory category = find(id);
        String name = request.name().trim();
        if (categoryRepo.findByNameIgnoreCase(name).filter(other -> !other.getId().equals(id)).isPresent()) {
            throw new DuplicateResourceException("A category with this name already exists: " + name);
        }
        category.setName(name);
        category.setKind(request.kind());
        return toResponse(category);
    }

    @Transactional
    public ExpenseCategoryResponse activate(UUID id) {
        ExpenseCategory category = find(id);
        category.setStatus(ERecordStatus.ACTIVE);
        return toResponse(category);
    }

    /** New bills can no longer use it; bills that already do are unaffected. */
    @Transactional
    public ExpenseCategoryResponse deactivate(UUID id) {
        ExpenseCategory category = find(id);
        category.setStatus(ERecordStatus.INACTIVE);
        return toResponse(category);
    }

    private ExpenseCategory find(UUID id) {
        return categoryRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Expense category", id));
    }

    private static ExpenseCategoryResponse toResponse(ExpenseCategory c) {
        return new ExpenseCategoryResponse(c.getId(), c.getName(), c.getKind(), c.getStatus());
    }
}
