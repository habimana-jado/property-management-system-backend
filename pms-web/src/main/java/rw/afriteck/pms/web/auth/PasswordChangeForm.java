package rw.afriteck.pms.web.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PasswordChangeForm {
    @NotBlank
    private String currentPassword;
    @NotBlank
    @Size(max = 128)
    private String newPassword;
    @NotBlank
    private String confirmPassword;
}
