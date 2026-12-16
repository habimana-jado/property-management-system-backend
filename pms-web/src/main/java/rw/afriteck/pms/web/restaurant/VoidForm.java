package rw.afriteck.pms.web.restaurant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class VoidForm {
    @NotBlank
    @Size(max = 250)
    private String reason;
}
