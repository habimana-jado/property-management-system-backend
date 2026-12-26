package rw.afriteck.pms.web.restaurant;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rw.afriteck.pms.common.enums.EPaymentMethod;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.property.service.HotelService;
import rw.afriteck.pms.restaurant.dtos.*;
import rw.afriteck.pms.restaurant.security.RestaurantPermissions;
import rw.afriteck.pms.restaurant.service.*;
import rw.afriteck.pms.web.support.DiscountForm;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.UiUser;

import rw.afriteck.pms.credit.security.CreditPermissions;
import rw.afriteck.pms.restaurant.dtos.CloseOnCreditRequest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * One table: its bill, the order panel, and the bill actions.
 * Every handler delegates to the existing services, which own the rules, locks and branch checks;
 * the controller only adds the permission and turns a rule violation into a message on the page.
 */
@Controller
@RequestMapping("/restaurant/tables/{tableId}")
@RequiredArgsConstructor
class TableController {

    private static final DateTimeFormatter PRINTED = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final int DEFAULT_CREDIT_DAYS = 30;

    private final TableMasterService tables;
    private final TableBillService bills;
    private final OrderService orders;
    private final MenuMasterService menus;
    private final MenuCategoryService categories;
    private final HotelService hotels;
    private final UiUser user;

    // ------------------------------------------------------------------ view

    @GetMapping
    @PreAuthorize(RestaurantAccess.FLOOR)
    String view(@PathVariable UUID tableId, Model model) {
        TableMasterResponse table = tables.findOne(tableId);              // branch-checked: later lookups rely on it
        TableBillResponse bill = bills.requestBill(tableId);              // read only; empty() when no open bill

        List<TableMasterResponse> others = tables.findByRestaurantAndActive(table.restaurantId(), PageRequest.of(0, 500))
                .getContent().stream().filter(t -> !t.id().equals(tableId))
                .sorted(Comparator.comparingInt((TableMasterResponse t) -> t.tableNumber().length())
                        .thenComparing(TableMasterResponse::tableNumber, String.CASE_INSENSITIVE_ORDER))
                .toList();

        TableActions actions = TableActions.compute(table, bill, others, user::has);

        // the discount rule (percent / amount, reason) is only needed when the bill carries one
        if (bill != null && bill.discountAmount() != null && bill.discountAmount().signum() > 0) {
            bills.findActiveBillId(tableId).ifPresent(id -> model.addAttribute("discount", bills.discountOf(id)));
        }
        model.addAttribute("table", table);
        model.addAttribute("bill", bill);
        model.addAttribute("actions", actions);
        model.addAttribute("freeTables", others.stream().filter(t -> t.tableStatus().name().equals("AVAILABLE")).toList());
        model.addAttribute("busyTables", others.stream().filter(t -> !t.tableStatus().name().equals("AVAILABLE")).toList());
        model.addAttribute("paymentMethods", EPaymentMethod.values());
        model.addAttribute("canCredit", actions.pay() && user.has(CreditPermissions.Code.GRANT));          // pay + grant credit, as the service requires
        model.addAttribute("canNewCustomer", user.has(CreditPermissions.Code.CUSTOMER_MANAGE));
        model.addAttribute("defaultDue", LocalDate.now().plusDays(DEFAULT_CREDIT_DAYS));
        model.addAttribute("menuGroups", actions.order() ? menuGroups(table.restaurantId()) : List.of());
        return "restaurant/table";
    }

    private List<MenuGroup> menuGroups(UUID restaurantId) {
        Map<UUID, String> names = categories.findByRestaurant(restaurantId, PageRequest.of(0, 200)).getContent().stream()
                .collect(Collectors.toMap(MenuCategoryResponse::id, MenuCategoryResponse::name, (a, b) -> a));
        List<MenuMasterResponse> items = menus.findByRestaurantAndActive(restaurantId, PageRequest.of(0, 500)).getContent();

        Map<String, List<MenuMasterResponse>> grouped = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (MenuMasterResponse item : items) {
            String category = item.menuCategoryId() == null ? "" : names.getOrDefault(item.menuCategoryId(), "");
            grouped.computeIfAbsent(category, k -> new ArrayList<>()).add(item);
        }
        return grouped.entrySet().stream()
                .map(e -> new MenuGroup(e.getKey(), e.getValue().stream()
                        .sorted(Comparator.comparing(MenuMasterResponse::menuItemName, String.CASE_INSENSITIVE_ORDER)).toList()))
                .toList();
    }

    // ------------------------------------------------------------------ orders

    @PostMapping("/orders")
    @PreAuthorize(RestaurantPermissions.Has.ORDER_PLACE)
    String placeOrder(@PathVariable UUID tableId, @Valid @ModelAttribute OrderForm form, BindingResult result,
                      RedirectAttributes ra) {
        if (result.hasErrors()) {
            return back(tableId, ra, Flash.error("restaurant.order.invalid"));
        }
        List<OrderLineRequest> lines = form.getLines().stream()
                .map(l -> new OrderLineRequest(l.getMenuItemId(), l.getQuantity(), blankToNull(l.getRemarks())))
                .toList();
        try {
            OrderPlacementResponse placed = orders.placeOrder(tableId, new PlaceOrderRequest(lines));
            ra.addFlashAttribute("ticket", placed);                        // shown once, printable for kitchen and bar
            return back(tableId, ra, Flash.success("restaurant.order.placed", placed.billNo()));
        } catch (BusinessException e) {
            return back(tableId, ra, Flash.errorText(e.getMessage()));
        }
    }

    @PostMapping("/items/{itemId}/void")
    @PreAuthorize(RestaurantPermissions.Has.BILL_VOID_ITEM)
    String voidItem(@PathVariable UUID tableId, @PathVariable UUID itemId,
                    @Valid @ModelAttribute VoidForm form, BindingResult result, RedirectAttributes ra) {
        if (result.hasErrors()) {
            return back(tableId, ra, Flash.error("restaurant.reason.required"));
        }
        return act(tableId, ra, "restaurant.item.voided", () -> orders.voidItem(itemId, new VoidItemRequest(form.getReason().trim())));
    }

    // ------------------------------------------------------------------ bill

    /** Returns the printable bill directly. Asking twice is harmless: the status stays BILL_REQUESTED. */
    @PostMapping("/request-bill")
    @PreAuthorize(RestaurantPermissions.Has.BILL_REQUEST)
    String requestBill(@PathVariable UUID tableId, Model model, RedirectAttributes ra) {
        try {
            BillSnapshotResponse snapshot = bills.requestBillItemsCombined(tableId);
            model.addAttribute("snapshot", snapshot);
            if (snapshot.discountAmount() != null && snapshot.discountAmount().signum() > 0) {
                bills.findActiveBillId(tableId).ifPresent(id -> model.addAttribute("discount", bills.discountOf(id)));
            }
            model.addAttribute("tableId", tableId);
            model.addAttribute("hotelName", hotels.findCurrent().hotelName());
            model.addAttribute("printedAt", LocalDateTime.now().format(PRINTED));
            return "restaurant/bill-print";
        } catch (BusinessException e) {
            return back(tableId, ra, Flash.errorText(e.getMessage()));
        }
    }

    @PostMapping("/pay")
    @PreAuthorize(RestaurantPermissions.Has.BILL_PAY)
    String pay(@PathVariable UUID tableId, @Valid @ModelAttribute PaymentForm form, BindingResult result,
               RedirectAttributes ra) {
        if (result.hasErrors()) {
            return back(tableId, ra, Flash.error("restaurant.payment.invalid"));
        }
        return act(tableId, ra, "restaurant.payment.recorded", () -> bills.recordPayment(activeBillId(tableId),
                new RecordPaymentRequest(form.getAmount(), form.getMethod(), blankToNull(form.getReference()))));
    }

    /** A whole-bill discount (percent or amount) with a reason; only before any payment. */
    @PostMapping("/discount")
    @PreAuthorize(RestaurantPermissions.Has.BILL_DISCOUNT)
    String discount(@PathVariable UUID tableId, @Valid @ModelAttribute DiscountForm form, BindingResult result,
                    RedirectAttributes ra) {
        if (result.hasErrors()) {
            return back(tableId, ra, Flash.error("restaurant.discount.invalid"));
        }
        return act(tableId, ra, "restaurant.discount.applied", () -> bills.applyDiscount(activeBillId(tableId), form.toRequest()));
    }

    @PostMapping("/discount/remove")
    @PreAuthorize(RestaurantPermissions.Has.BILL_DISCOUNT)
    String removeDiscount(@PathVariable UUID tableId, RedirectAttributes ra) {
        return act(tableId, ra, "restaurant.discount.removed", () -> bills.removeDiscount(activeBillId(tableId)));
    }

    @PostMapping("/comp")
    @PreAuthorize(RestaurantPermissions.Has.BILL_COMP)
    String comp(@PathVariable UUID tableId, @Valid @ModelAttribute CompForm form, BindingResult result,
                RedirectAttributes ra) {
        if (result.hasErrors()) {
            return back(tableId, ra, Flash.error("restaurant.comp.invalid"));
        }
        return act(tableId, ra, "restaurant.comp.done", () -> bills.compBill(activeBillId(tableId),
                new CompBillRequest(form.getReason().trim(), form.getAuthorizedBy().trim())));
    }

    /** Puts the unpaid remainder on a credit customer's account; the table is freed. Needs both the payment and the grant permission. */
    @PostMapping("/credit")
    @PreAuthorize(RestaurantPermissions.Has.BILL_PAY + " and hasAuthority('" + CreditPermissions.Code.GRANT + "')")
    String closeOnCredit(@PathVariable UUID tableId, @Valid @ModelAttribute CreditForm form, BindingResult result,
                         RedirectAttributes ra) {
        if (result.hasErrors()) {
            return back(tableId, ra, Flash.error("restaurant.credit.invalid"));
        }
        return act(tableId, ra, "restaurant.credit.done", () -> bills.closeBillOnCredit(activeBillId(tableId),
                new CloseOnCreditRequest(form.getCustomerId(), form.getDueDate())));
    }

    // ------------------------------------------------------------------ split / merge

    @PostMapping("/split")
    @PreAuthorize(RestaurantPermissions.Has.TABLE_SPLIT_MERGE)
    String split(@PathVariable UUID tableId, @Valid @ModelAttribute SplitForm form, BindingResult result,
                 RedirectAttributes ra) {
        if (result.hasErrors()) {
            return back(tableId, ra, Flash.error("restaurant.split.invalid"));
        }
        return act(tableId, ra, "restaurant.split.done",
                () -> orders.splitTable(tableId, new SplitTableRequest(form.getTargetTableId(), form.getItemIds())));
    }

    /** The table in the path is the destination: the source table's items move onto it. */
    @PostMapping("/merge")
    @PreAuthorize(RestaurantPermissions.Has.TABLE_SPLIT_MERGE)
    String merge(@PathVariable UUID tableId, @Valid @ModelAttribute MergeForm form, BindingResult result,
                 RedirectAttributes ra) {
        if (result.hasErrors()) {
            return back(tableId, ra, Flash.error("restaurant.merge.invalid"));
        }
        return act(tableId, ra, "restaurant.merge.done",
                () -> orders.mergeTable(tableId, new MergeTableRequest(form.getSourceTableId())));
    }

    // ------------------------------------------------------------------ helpers

    /** The bill id always comes from the table, never from the request, so a bill cannot be paid from another table's page. */
    private UUID activeBillId(UUID tableId) {
        return bills.findActiveBillId(tableId)
                .orElseThrow(() -> new BusinessRuleViolationException("NO_ACTIVE_BILL", "This table has no open bill"));
    }

    private String act(UUID tableId, RedirectAttributes ra, String okKey, Supplier<?> call) {
        try {
            call.get();
            return back(tableId, ra, Flash.success(okKey));
        } catch (BusinessException e) {
            return back(tableId, ra, Flash.errorText(e.getMessage()));
        }
    }

    private static String back(UUID tableId, RedirectAttributes ra, Flash flash) {
        ra.addFlashAttribute("flash", flash);
        return "redirect:/restaurant/tables/" + tableId;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
