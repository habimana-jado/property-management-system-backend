package rw.afriteck.pms.restaurant.dtos;

import java.time.Instant;
import java.util.List;

/** Takings of one restaurant in [from, to): the total and one entry per cashier (biggest first). */
public record TakingsSummary(Instant from, Instant to, TakingsTotals total, List<CashierTakings> cashiers) {}
