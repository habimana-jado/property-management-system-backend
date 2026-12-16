package rw.afriteck.pms.web.restaurant;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class OrderLineForm {
    @NotNull
    private UUID menuItemId;
    @NotNull
    @Min(1)
    @Max(999)
    private Integer quantity;
    @Size(max = 200)
    private String remarks;
}
