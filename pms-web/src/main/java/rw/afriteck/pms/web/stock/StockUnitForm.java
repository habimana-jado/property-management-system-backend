package rw.afriteck.pms.web.stock;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import rw.afriteck.pms.stock.api.enums.EUnitGroup;

import java.math.BigDecimal;

/** Create (code, name, group, factor) and rename (name only). Code, group and factor never change afterwards. */
@Getter
@Setter
public class StockUnitForm {
    @Pattern(regexp = "|[A-Za-z0-9][A-Za-z0-9._-]{0,19}")
    private String code;

    @NotBlank
    @Size(max = 100)
    private String name;

    private EUnitGroup unitGroup = EUnitGroup.COUNT;

    @DecimalMin("0.000001")
    @Digits(integer = 12, fraction = 6)
    private BigDecimal factorToGroupBase = BigDecimal.ONE;

    public void setName(String v) { this.name = v == null ? null : v.trim(); }
    public void setCode(String v) { this.code = v == null ? null : v.trim(); }
}
