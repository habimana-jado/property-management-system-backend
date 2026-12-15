package rw.afriteck.pms.web.hotel;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

/** The hotel code is deliberately absent: it is immutable. */
@Getter
@Setter
public class HotelProfileForm {
    @NotBlank
    private String hotelName;
    @NotBlank
    @Email
    private String email;
    private String websiteUrl;
    private String slogan;
}
