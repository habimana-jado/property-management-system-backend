package rw.afriteck.pms.web.stock;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import rw.afriteck.pms.stock.api.enums.EItemType;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
public class StockItemForm {
    /** Only used when creating; the code never changes afterwards. */
    @Pattern(regexp = "|[A-Za-z0-9][A-Za-z0-9._-]{0,49}")
    private String code;

    @NotBlank
    @Size(max = 200)
    private String name;

    @Size(max = 1000)
    private String description;

    @NotNull
    private UUID categoryId;

    @NotNull
    private UUID baseUnitId;

    @NotNull
    private EItemType itemType = EItemType.SELLABLE;

    @PositiveOrZero
    private BigDecimal reorderLevel;

    public void setName(String v) { this.name = v == null ? null : v.trim(); }
    public void setCode(String v) { this.code = v == null ? null : v.trim(); }
}
