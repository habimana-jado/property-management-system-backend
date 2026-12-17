package rw.afriteck.pms.web.setup;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.Locale;

@Getter
@Setter
public class RestaurantForm {
    @NotBlank
    @Size(max = 255)
    private String restaurantName;

    /** Optional; blank is stored as "no TIN". */
    @Size(max = 255)
    private String tinNumber;

    /** Required when creating, never changed afterwards (the service refuses a code on update). */
    @Pattern(regexp = "^[A-Z0-9]{2,6}$")
    private String restaurantCode;

    public void setRestaurantCode(String v) {
        this.restaurantCode = v == null || v.isBlank() ? null : v.trim().toUpperCase(Locale.ROOT);
    }

    public void setRestaurantName(String v) { this.restaurantName = v == null ? null : v.trim(); }

    public void setTinNumber(String v) { this.tinNumber = v == null || v.isBlank() ? null : v.trim(); }
}
