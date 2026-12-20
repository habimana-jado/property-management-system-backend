package rw.afriteck.pms.web.expense;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** The reason that must accompany a void or a cancellation. */
@Getter
@Setter
public class ReasonForm {
    @NotBlank
    @Size(max = 255)
    private String reason;
}
