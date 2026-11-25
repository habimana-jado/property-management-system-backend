package rw.afriteck.pms.restaurant.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.tenant.TenantOwned;
import rw.afriteck.pms.restaurant.enums.ETableStatus;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "table_masters",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_table_master_restaurant_name",
                columnNames = {"restaurant_id", "table_number"}
        ))
public class TableMaster extends TenantOwned {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String tableNumber;

    private int tableCapacity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ETableStatus tableStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ERecordStatus recordStatus;

    @ManyToOne
    @JoinColumn(name = "restaurant_id")
    private Restaurant restaurant;
}
