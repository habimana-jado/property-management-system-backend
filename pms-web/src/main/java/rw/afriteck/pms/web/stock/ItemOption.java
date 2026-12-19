package rw.afriteck.pms.web.stock;

import rw.afriteck.pms.stock.api.setup.ItemView;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One selectable item for the line entry. {@code units} is "unitId~code|unitId~code" with the base unit first,
 * then its packagings; the page script splits it to fill the unit list.
 */
public record ItemOption(UUID id, String label, String baseUnitCode, String units) {

    static ItemOption of(ItemView i) {
        StringBuilder u = new StringBuilder().append(i.baseUnitId()).append('~').append(i.baseUnitCode());
        i.packagings().forEach(p -> u.append('|').append(p.unitId()).append('~').append(p.unitCode()));
        return new ItemOption(i.id(), i.code() + " - " + i.name(), i.baseUnitCode(), u.toString());
    }

    /** The code of one of this item's units, or "" if the id is not one of them. */
    String unitCode(UUID unitId) {
        if (unitId == null) return "";
        for (String part : units.split("\\|")) {
            String[] kv = part.split("~", 2);
            if (kv.length == 2 && kv[0].equals(unitId.toString())) return kv[1];
        }
        return "";
    }

    static List<ItemOption> all(List<ItemView> views) {
        List<ItemOption> out = new ArrayList<>();
        views.forEach(v -> out.add(of(v)));
        return out;
    }
}
