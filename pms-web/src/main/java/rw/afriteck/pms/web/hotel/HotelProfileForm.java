package rw.afriteck.pms.web.hotel;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalTime;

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
    /** When the business day starts (HH:mm); daily figures such as cashier takings follow it. */
    @NotNull
    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime businessDayStart = LocalTime.MIDNIGHT;
}
