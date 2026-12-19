package rw.afriteck.pms.web.stock;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import rw.afriteck.pms.stock.api.enums.EStoreType;

@Getter
@Setter
public class StoreForm {
    /** Only used when creating; the code never changes afterwards. */
    @Pattern(regexp = "|[A-Za-z0-9][A-Za-z0-9._-]{0,49}")
    private String code;

    @NotBlank
    @Size(max = 200)
    private String name;

    private EStoreType storeType = EStoreType.MAIN;

    public void setName(String v) { this.name = v == null ? null : v.trim(); }
    public void setCode(String v) { this.code = v == null ? null : v.trim(); }
}
