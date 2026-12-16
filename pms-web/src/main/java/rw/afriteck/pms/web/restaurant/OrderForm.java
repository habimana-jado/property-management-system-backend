package rw.afriteck.pms.web.restaurant;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/** Staged on the page (client side), saved in one request: lines[0].menuItemId, lines[0].quantity, ... */
@Getter
@Setter
public class OrderForm {
    @Valid
    @NotEmpty
    @Size(max = 100)
    private List<OrderLineForm> lines = new ArrayList<>();
}
