package rw.afriteck.pms.web.setup;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TableForm {
    @NotBlank
    @Size(max = 50)
    private String tableNumber;

    @NotNull
    @Min(1)
    @Max(500)
    private Integer tableCapacity;

    public void setTableNumber(String v) { this.tableNumber = v == null ? null : v.trim(); }
}
