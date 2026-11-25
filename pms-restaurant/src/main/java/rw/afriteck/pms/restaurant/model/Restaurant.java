package rw.afriteck.pms.restaurant.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.tenant.TenantOwned;
import rw.afriteck.pms.property.model.HotelBranch;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "restaurants",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_restaurant_hotel_branch_name",
                        columnNames = {"hotel_branch_id", "restaurant_name"}),
                @UniqueConstraint(name = "uk_restaurant_hotel_tin",
                        columnNames = {"hotel_id", "tin_number"}),
                @UniqueConstraint(name = "uk_restaurant_hotel_code",
                        columnNames = {"hotel_id", "restaurant_code"})
        })
public class Restaurant extends TenantOwned {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String restaurantName;

    @Column(nullable = false)
    private String tinNumber;

    @Column(nullable = false, length = 6)
    private String restaurantCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ERecordStatus status;

    private BigDecimal taxRate;

    @ManyToOne
    @JoinColumn(name = "hotel_branch_id")
    private HotelBranch hotelBranch;
}
