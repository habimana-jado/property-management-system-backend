package rw.afriteck.pms.stock.internal.service;

import rw.afriteck.pms.common.tenant.TenantContext;
import rw.afriteck.pms.stock.internal.model.UnitOfMeasure;

/**
 * Units are either system units (no hotel, shared by everybody) or custom units owned by one hotel. A hotel sees the
 * system units and its own; a unit of another hotel looks exactly like a unit that does not exist. Platform operators
 * (no tenant) see system units only. Every lookup of a unit by id goes through this check.
 */
final class UnitVisibility {

    private UnitVisibility() {}

    static boolean visibleToCurrentTenant(UnitOfMeasure unit) {
        return unit.getHotelId() == null || TenantContext.get().map(unit.getHotelId()::equals).orElse(false);
    }
}
