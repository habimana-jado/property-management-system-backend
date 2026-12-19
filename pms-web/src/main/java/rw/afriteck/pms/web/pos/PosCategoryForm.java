package rw.afriteck.pms.web.pos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PosCategoryForm {
    @NotBlank
    @Size(max = 100)
    private String categoryName;

    public void setCategoryName(String v) { this.categoryName = v == null ? null : v.trim(); }
}
