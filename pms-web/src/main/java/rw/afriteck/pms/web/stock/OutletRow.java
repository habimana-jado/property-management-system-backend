package rw.afriteck.pms.web.stock;

import rw.afriteck.pms.stock.api.enums.EOutletType;
import rw.afriteck.pms.stock.api.setup.AssignmentView;

import java.util.List;
import java.util.UUID;

/** One outlet (a restaurant or a POS terminal) with the stores that serve it. Public so templates can call its accessors. */
public record OutletRow(EOutletType outletType, UUID id, String name, boolean active, List<AssignmentView> assignments) {}
