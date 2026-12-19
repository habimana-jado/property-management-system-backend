package rw.afriteck.pms.web.stock;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
public class StockLineForm {
    private UUID itemId;
    private BigDecimal quantity;
    private UUID unitId;
}
