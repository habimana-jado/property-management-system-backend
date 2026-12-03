package rw.afriteck.pms.expense.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.tenant.AuditableTenantOwned;
import rw.afriteck.pms.expense.enums.EExpenseKind;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "expense_category",
        uniqueConstraints = @UniqueConstraint(name = "uk_expense_category_hotel_name",
                columnNames = {"hotel_id", "name"}))
public class ExpenseCategory extends AuditableTenantOwned {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EExpenseKind kind;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ERecordStatus status = ERecordStatus.ACTIVE;
}
