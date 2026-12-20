package rw.afriteck.pms.web.expense;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import rw.afriteck.pms.expense.enums.EExpenseKind;

@Getter
@Setter
public class CategoryForm {
    @NotBlank
    @Size(max = 100)
    private String name;

    @NotNull
    private EExpenseKind kind = EExpenseKind.OPERATING;
}
