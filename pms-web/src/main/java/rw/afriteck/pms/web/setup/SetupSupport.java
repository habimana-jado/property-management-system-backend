package rw.afriteck.pms.web.setup;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.validation.BindingResult;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Comparator;
import java.util.UUID;

/** Small helpers shared by the setup controllers. */
final class SetupSupport {
    private SetupSupport() {}

    static final String BASE = "/admin/setup";

    /** "redirect:/admin/setup/tables?branchId=..&restaurantId=.." (null parameters are left out). */
    static String redirect(String page, UUID branchId, UUID restaurantId) {
        return "redirect:" + UriComponentsBuilder.fromPath(BASE + page)
                .queryParamIfPresent("branchId", java.util.Optional.ofNullable(branchId))
                .queryParamIfPresent("restaurantId", java.util.Optional.ofNullable(restaurantId))
                .build().toUriString();
    }

    /** Table numbers sort the way people read them: T2 before T10. */
    static final Comparator<String> TABLE_ORDER =
            Comparator.comparingInt(String::length).thenComparing(String.CASE_INSENSITIVE_ORDER);

    static boolean sameName(String a, String b) {
        return a != null && b != null && a.trim().equalsIgnoreCase(b.trim());
    }

    /**
     * Turns a unique-constraint failure into a field error. The services do not pre-check uniqueness, the database does,
     * and the constraint name says which rule was hit. Returns false when the failure is something else.
     */
    static boolean rejectDuplicate(DataIntegrityViolationException e, BindingResult result) {
        String msg = rootMessage(e);
        if (msg.contains("uk_restaurant_hotel_code")) {
            result.rejectValue("restaurantCode", "setup.duplicate.code", "This code is already used in the hotel");
        } else if (msg.contains("uk_restaurant_hotel_branch_name")) {
            result.rejectValue("restaurantName", "setup.duplicate.name", "This name is already used in the branch");
        } else if (msg.contains("uk_table_master_restaurant_name")) {
            result.rejectValue("tableNumber", "setup.duplicate.name", "This table number already exists");
        } else if (msg.contains("uk_menu_category_restaurant_name")) {
            result.rejectValue("name", "setup.duplicate.name", "This name is already used");
        } else {
            return false;
        }
        return true;
    }

    private static String rootMessage(Throwable t) {
        Throwable r = t;
        while (r.getCause() != null && r.getCause() != r) r = r.getCause();
        return String.valueOf(r.getMessage());
    }
}
