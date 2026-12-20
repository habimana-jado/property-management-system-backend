package rw.afriteck.pms.web.expense;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class VendorForm {
    @NotBlank
    @Size(max = 150)
    private String name;

    @Size(max = 30)
    private String phone;

    @Email
    @Size(max = 150)
    private String email;

    @Size(max = 50)
    private String tinNumber;

    @Size(max = 255)
    private String address;

    @Size(max = 500)
    private String notes;
}
