package rw.afriteck.pms.stock.api.setup;

import rw.afriteck.pms.stock.api.enums.EUnitGroup;

import java.math.BigDecimal;
import java.util.UUID;

/** system = a unit shared by every hotel (read-only for hotels); otherwise a custom unit of the current hotel. */
public record UnitView(UUID id, String code, String name, EUnitGroup unitGroup, BigDecimal factorToGroupBase,
                       boolean system, boolean active) {}
