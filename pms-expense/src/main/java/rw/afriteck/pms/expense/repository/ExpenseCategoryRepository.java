package rw.afriteck.pms.expense.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.expense.model.ExpenseCategory;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExpenseCategoryRepository extends JpaRepository<ExpenseCategory, UUID> {

    Optional<ExpenseCategory> findByNameIgnoreCase(String name);

    List<ExpenseCategory> findAllByOrderByNameAsc();

    List<ExpenseCategory> findByStatusOrderByNameAsc(ERecordStatus status);
}
