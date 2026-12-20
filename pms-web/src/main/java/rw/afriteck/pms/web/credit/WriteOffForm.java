package rw.afriteck.pms.web.credit;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class WriteOffForm {
    @NotBlank
    @Size(max = 250)
    private String reason;

    public void setReason(String v) { this.reason = v == null ? null : v.trim(); }
}
