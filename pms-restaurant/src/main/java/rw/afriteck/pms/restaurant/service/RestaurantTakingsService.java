package rw.afriteck.pms.restaurant.service;

import rw.afriteck.pms.restaurant.dtos.TakingsSummary;

import java.time.Instant;
import java.util.UUID;

public interface RestaurantTakingsService {

    /**
     * What was taken in a restaurant between {@code from} (inclusive) and {@code to} (exclusive): payments by method
     * (counted at the time they were recorded, whatever day the bill was opened) and credit granted by closing bills
     * on a customer's account. With {@code cashierUserId} only that user's figures are returned; with null, everybody's.
     * Branch-checked: a branch-bound caller can only ask about a restaurant of its own branch.
     */
    TakingsSummary takings(UUID restaurantId, Instant from, Instant to, UUID cashierUserId);
}
