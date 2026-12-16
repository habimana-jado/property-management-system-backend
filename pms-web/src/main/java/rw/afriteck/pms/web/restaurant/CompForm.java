package rw.afriteck.pms.web.restaurant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CompForm {
    @NotBlank
    @Size(max = 250)
    private String reason;
    @NotBlank
    @Size(max = 100)
    private String authorizedBy;
}
