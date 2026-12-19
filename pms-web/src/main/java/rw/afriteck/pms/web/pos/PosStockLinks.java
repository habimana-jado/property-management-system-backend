package rw.afriteck.pms.web.pos;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import rw.afriteck.pms.stock.api.CatalogSetupApi;
import rw.afriteck.pms.stock.api.query.ItemSearch;
import rw.afriteck.pms.stock.api.setup.ItemView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The ONLY place in the POS screens that reads the stock module (through its public {@code stock.api}).
 * It feeds the "stock item" picker of the product form. If the stock screens change how items are found,
 * this is the one class to adjust.
 */
@Component
@RequiredArgsConstructor
class PosStockLinks {

    private static final int MAX_OPTIONS = 30;

    private final CatalogSetupApi stockCatalog;

    /** Active stock items matching the typed text, as (id, "name (code)") pairs. */
    List<Map.Entry<UUID, String>> options(String q) {
        List<Map.Entry<UUID, String>> out = new ArrayList<>();
        stockCatalog.searchItems(new ItemSearch(q, null, null, true), 0, MAX_OPTIONS).items()
                .forEach(it -> out.add(Map.entry(it.id(), it.name() + " (" + it.code() + ")")));
        return out;
    }

    /** Label of the linked item so the picker shows it before any search; null when it cannot be read. */
    String label(UUID stockItemId) {
        if (stockItemId == null) return null;
        try {
            ItemView v = stockCatalog.item(stockItemId);
            return v.name() + " (" + v.code() + ")";
        } catch (RuntimeException e) {
            return null;
        }
    }
}
