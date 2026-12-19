package rw.afriteck.pms.web.stock;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One form for every document kind. For transfers storeId is the source and toStoreId the destination. */
@Getter
@Setter
public class StockDocForm {
    private UUID storeId;
    private UUID toStoreId;
    @Size(max = 200)
    private String supplierName;
    @Size(max = 100)
    private String externalReference;
    /** The note, or the reason for kinds that require one. */
    @Size(max = 500)
    private String note;
    private List<StockLineForm> lines = new ArrayList<>();
}
