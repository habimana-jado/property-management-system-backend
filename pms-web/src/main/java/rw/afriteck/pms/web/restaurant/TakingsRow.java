package rw.afriteck.pms.web.restaurant;

import rw.afriteck.pms.restaurant.dtos.TakingsTotals;

/** One cashier's line on the daily takings page. */
public record TakingsRow(String name, TakingsTotals totals) {}
