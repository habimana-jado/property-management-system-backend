package rw.afriteck.pms.web.restaurant;

import rw.afriteck.pms.restaurant.dtos.MenuMasterResponse;

import java.util.List;

/** One category heading with its items, as shown in the order panel. */
record MenuGroup(String category, List<MenuMasterResponse> items) {}
