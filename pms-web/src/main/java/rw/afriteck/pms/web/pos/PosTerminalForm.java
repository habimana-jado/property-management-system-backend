package rw.afriteck.pms.web.pos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PosTerminalForm {
    @NotBlank
    @Size(max = 30)
    private String code;

    @NotBlank
    @Size(max = 100)
    private String name;

    public void setCode(String v) { this.code = v == null ? null : v.trim(); }

    public void setName(String v) { this.name = v == null ? null : v.trim(); }
}
