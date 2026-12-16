package rw.afriteck.pms.web.restaurant;

import rw.afriteck.pms.restaurant.security.RestaurantPermissions.Code;

/** SpEL strings for the floor and table screens; every individual action keeps its own permission. */
final class RestaurantAccess {
    private RestaurantAccess() {}

    /** Seeing tables and bills: anyone who can place orders or view bills (waiters, cashiers, accountants). */
    static final String FLOOR = "hasAnyAuthority('" + Code.ORDER_PLACE + "','" + Code.BILL_VIEW + "')";
}
