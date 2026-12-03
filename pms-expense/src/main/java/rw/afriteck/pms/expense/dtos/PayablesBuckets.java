package rw.afriteck.pms.expense.dtos;

import rw.afriteck.pms.expense.enums.EPayablesBucket;

import java.math.BigDecimal;
import java.util.Map;

public record PayablesBuckets(BigDecimal current, BigDecimal days1To30, BigDecimal days31To60,
                              BigDecimal days61To90, BigDecimal over90, BigDecimal total) {

    public static PayablesBuckets from(Map<EPayablesBucket, BigDecimal> amounts) {
        BigDecimal current = amounts.getOrDefault(EPayablesBucket.CURRENT, BigDecimal.ZERO);
        BigDecimal d30 = amounts.getOrDefault(EPayablesBucket.DAYS_1_30, BigDecimal.ZERO);
        BigDecimal d60 = amounts.getOrDefault(EPayablesBucket.DAYS_31_60, BigDecimal.ZERO);
        BigDecimal d90 = amounts.getOrDefault(EPayablesBucket.DAYS_61_90, BigDecimal.ZERO);
        BigDecimal over = amounts.getOrDefault(EPayablesBucket.OVER_90, BigDecimal.ZERO);
        return new PayablesBuckets(current, d30, d60, d90, over, current.add(d30).add(d60).add(d90).add(over));
    }
}
