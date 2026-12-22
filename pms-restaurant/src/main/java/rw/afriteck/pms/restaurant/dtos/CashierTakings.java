package rw.afriteck.pms.restaurant.dtos;

import java.util.UUID;

/** One user's takings. userId is null for payments saved before auditing recorded who took them. */
public record CashierTakings(UUID userId, TakingsTotals totals) {}
