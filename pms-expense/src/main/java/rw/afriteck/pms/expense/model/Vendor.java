package rw.afriteck.pms.expense.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.tenant.AuditableTenantOwned;

import java.util.UUID;

/** Someone the hotel buys from: a supplier, a transporter, a utility company. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "expense_vendor",
        uniqueConstraints = @UniqueConstraint(name = "uk_expense_vendor_hotel_name",
                columnNames = {"hotel_id", "name"}))
public class Vendor extends AuditableTenantOwned {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 30)
    private String phone;

    @Column(length = 150)
    private String email;

    @Column(name = "tin_number", length = 50)
    private String tinNumber;

    @Column(length = 255)
    private String address;

    @Column(length = 500)
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ERecordStatus status = ERecordStatus.ACTIVE;
}
