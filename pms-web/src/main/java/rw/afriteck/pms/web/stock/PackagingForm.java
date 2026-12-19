package rw.afriteck.pms.web.stock;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
public class PackagingForm {
    @NotNull
    private UUID unitId;

    /** How many base units one of this packaging holds (a crate of 24 bottles: 24). */
    @NotNull
    @Positive
    private BigDecimal quantityInBaseUnit;
}
