package rw.afriteck.pms.web.hotel;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class BranchForm {
    @NotBlank
    @Size(max = 255)
    private String name;

    @NotBlank
    @Size(max = 255)
    private String location;

    @Size(max = 50)
    private String contactNumber1;

    @Size(max = 50)
    private String contactNumber2;

    public void setName(String v) { this.name = v == null ? null : v.trim(); }
    public void setLocation(String v) { this.location = v == null ? null : v.trim(); }
}
