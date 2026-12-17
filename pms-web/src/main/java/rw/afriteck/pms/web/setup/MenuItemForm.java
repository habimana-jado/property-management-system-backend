package rw.afriteck.pms.web.setup;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import rw.afriteck.pms.restaurant.enums.EMenuItemType;
import rw.afriteck.pms.restaurant.enums.EPackageType;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
public class MenuItemForm {
    @NotBlank
    @Size(max = 255)
    private String menuItemName;

    @NotNull
    @DecimalMin(value = "0.0", inclusive = false)
    @Digits(integer = 8, fraction = 2)
    private BigDecimal unitPrice;

    @NotNull
    private EMenuItemType menuItemType = EMenuItemType.FOOD;

    @NotNull
    private EPackageType packageType = EPackageType.PLATE;

    @NotNull
    private UUID menuCategoryId;

    /** Whether selling this item deducts stock. */
    private boolean trackInventory;

    /** "ITEM" (a stock item, one unit per sale) or "RECIPE"; only read when trackInventory is on. */
    private String stockSource = "ITEM";
    private UUID stockItemId;
    private UUID recipeId;

    public void setMenuItemName(String v) { this.menuItemName = v == null ? null : v.trim(); }
}
