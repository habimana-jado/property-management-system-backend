package rw.afriteck.pms.restaurant.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.afriteck.pms.common.enums.EPayableType;
import rw.afriteck.pms.common.exception.ResourceNotFoundException;
import rw.afriteck.pms.credit.dtos.CreditGrant;
import rw.afriteck.pms.credit.service.CreditService;
import rw.afriteck.pms.payment.dtos.PaymentTotal;
import rw.afriteck.pms.payment.service.PaymentService;
import rw.afriteck.pms.restaurant.dtos.CashierTakings;
import rw.afriteck.pms.restaurant.dtos.TakingsSummary;
import rw.afriteck.pms.restaurant.dtos.TakingsTotals;
import rw.afriteck.pms.restaurant.model.Restaurant;
import rw.afriteck.pms.restaurant.model.TableBill;
import rw.afriteck.pms.restaurant.repository.RestaurantRepo;
import rw.afriteck.pms.restaurant.repository.TableBillRepo;
import rw.afriteck.pms.restaurant.service.RestaurantTakingsService;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RestaurantTakingsServiceImpl implements RestaurantTakingsService {

    private final RestaurantRepo restaurantRepo;
    private final TableBillRepo tableBillRepo;
    private final PaymentService paymentService;      // the interface (see pitfall 1)
    private final CreditService creditService;
    private final RestaurantBranchAccess branchAccess;

    @Override
    @Transactional(readOnly = true)
    public TakingsSummary takings(UUID restaurantId, Instant from, Instant to, UUID cashierUserId) {
        Restaurant restaurant = restaurantRepo.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant", restaurantId));
        branchAccess.require(restaurant);

        List<PaymentTotal> payments = paymentService.totalsBetween(EPayableType.TABLE_BILL, from, to);
        List<CreditGrant> grants = creditService.grantsBetween(EPayableType.TABLE_BILL, from, to);

        // the payment and credit modules know bills only by id: keep the ones that belong to this restaurant
        Set<UUID> billIds = new HashSet<>();
        payments.forEach(p -> billIds.add(p.payableId()));
        grants.forEach(g -> billIds.add(g.sourceId()));
        Set<UUID> ofThisRestaurant = billIds.isEmpty() ? Set.of()
                : tableBillRepo.findAllById(billIds).stream()
                .filter(b -> restaurantId.equals(b.getTableMaster().getRestaurant().getId()))
                .map(TableBill::getId).collect(Collectors.toSet());

        Map<UUID, TakingsTotals> perUser = new LinkedHashMap<>();          // a null key holds payments with no recorded user
        for (PaymentTotal p : payments) {
            if (!ofThisRestaurant.contains(p.payableId()) || !wanted(cashierUserId, p.recordedByUserId())) continue;
            perUser.merge(p.recordedByUserId(), byMethod(p), TakingsTotals::plus);
        }
        for (CreditGrant g : grants) {
            if (!ofThisRestaurant.contains(g.sourceId()) || !wanted(cashierUserId, g.grantedByUserId())) continue;
            perUser.merge(g.grantedByUserId(), new TakingsTotals(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, g.amount()),
                    TakingsTotals::plus);
        }

        List<CashierTakings> cashiers = perUser.entrySet().stream()
                .map(e -> new CashierTakings(e.getKey(), e.getValue()))
                .sorted(Comparator.comparing((CashierTakings c) -> c.totals().received()).reversed())
                .toList();
        TakingsTotals total = cashiers.stream().map(CashierTakings::totals).reduce(TakingsTotals.zero(), TakingsTotals::plus);
        return new TakingsSummary(from, to, total, cashiers);
    }

    private static boolean wanted(UUID cashierUserId, UUID recordedBy) {
        return cashierUserId == null || cashierUserId.equals(recordedBy);
    }

    private static TakingsTotals byMethod(PaymentTotal p) {
        BigDecimal zero = BigDecimal.ZERO;
        return switch (p.method()) {
            case CASH -> new TakingsTotals(p.amount(), zero, zero, zero);
            case MOBILE_MONEY -> new TakingsTotals(zero, p.amount(), zero, zero);
            case CARD -> new TakingsTotals(zero, zero, p.amount(), zero);
        };
    }
}
