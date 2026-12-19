package rw.afriteck.pms.web.stock;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/** Recipe lines reuse StockLineForm: itemId is the ingredient. */
@Getter
@Setter
public class RecipeForm {
    @NotBlank
    @Size(max = 200)
    private String name;
    private List<StockLineForm> lines = new ArrayList<>();

    public void setName(String v) { this.name = v == null ? null : v.trim(); }
}
