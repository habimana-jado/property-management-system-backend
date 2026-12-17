package rw.afriteck.pms.web.setup;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** "Add several": T1 to T12, all with the same capacity. */
@Getter
@Setter
public class BulkTablesForm {
    @Size(max = 20)
    private String prefix = "T";

    @NotNull
    @Min(1)
    @Max(999)
    private Integer from = 1;

    @NotNull
    @Min(1)
    @Max(999)
    private Integer to;

    @NotNull
    @Min(1)
    @Max(500)
    private Integer capacity = 4;

    public void setPrefix(String v) { this.prefix = v == null ? "" : v.trim(); }
}
