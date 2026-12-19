package rw.afriteck.pms.web.pos;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
public class PosProductForm {
    @NotNull
    private UUID categoryId;

    /** Fixed once the product exists (it is part of the sales history). */
    @NotBlank
    @Size(max = 50)
    private String sku;

    @NotBlank
    @Size(max = 150)
    private String name;

    /** What the scanner reads; empty means none. */
    @Size(max = 50)
    private String barcode;

    @NotNull
    @DecimalMin(value = "0.0", inclusive = false)
    @Digits(integer = 8, fraction = 2)
    private BigDecimal unitPrice;

    /** Whether selling this product deducts stock. */
    private boolean trackInventory;

    /** The stock item this product sells; read only when trackInventory is on. */
    private UUID stockItemId;

    public void setSku(String v) { this.sku = v == null ? null : v.trim(); }

    public void setName(String v) { this.name = v == null ? null : v.trim(); }

    public void setBarcode(String v) { this.barcode = v == null ? null : v.trim(); }
}
