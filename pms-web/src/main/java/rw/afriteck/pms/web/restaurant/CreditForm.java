package rw.afriteck.pms.web.restaurant;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.UUID;

/** Closing a bill on credit: who owes it and when it is due. The amount is always the unpaid remainder. */
@Getter
@Setter
public class CreditForm {
    @NotNull
    private UUID customerId;

    @NotNull
    @FutureOrPresent
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dueDate;
}
