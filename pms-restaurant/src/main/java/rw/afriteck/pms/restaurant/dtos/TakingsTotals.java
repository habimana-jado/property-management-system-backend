package rw.afriteck.pms.restaurant.dtos;

import java.math.BigDecimal;

/**
 * What a cashier (or a whole restaurant) took in a period. Cash, mobile money and card are money received; credit is
 * the unpaid remainder of bills closed on a customer's account: it is not money in hand.
 */
public record TakingsTotals(BigDecimal cash, BigDecimal mobileMoney, BigDecimal card, BigDecimal credit) {

    public static TakingsTotals zero() {
        return new TakingsTotals(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    /** Cash + mobile money + card. */
    public BigDecimal received() {
        return cash.add(mobileMoney).add(card);
    }

    public TakingsTotals plus(TakingsTotals other) {
        return new TakingsTotals(cash.add(other.cash), mobileMoney.add(other.mobileMoney),
                card.add(other.card), credit.add(other.credit));
    }
}
