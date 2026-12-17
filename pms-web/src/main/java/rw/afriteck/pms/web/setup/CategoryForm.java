package rw.afriteck.pms.web.setup;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CategoryForm {
    @NotBlank
    @Size(max = 255)
    private String name;

    /** Position in the menu (smaller first). Left empty, an existing order is kept. */
    @Min(0)
    @Max(9999)
    private Integer displayOrder;

    public void setName(String v) { this.name = v == null ? null : v.trim(); }
}
