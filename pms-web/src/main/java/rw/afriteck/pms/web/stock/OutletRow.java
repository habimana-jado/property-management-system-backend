package rw.afriteck.pms.web.stock;

import rw.afriteck.pms.restaurant.dtos.RestaurantResponse;
import rw.afriteck.pms.stock.api.setup.AssignmentView;

import java.util.List;

/** One restaurant with the stores that serve it (public so templates can call its accessors). */
public record OutletRow(RestaurantResponse restaurant, List<AssignmentView> assignments) {}
