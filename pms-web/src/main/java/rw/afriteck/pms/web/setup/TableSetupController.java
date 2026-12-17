package rw.afriteck.pms.web.setup;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.restaurant.dtos.CreateTableMasterRequest;
import rw.afriteck.pms.restaurant.dtos.RestaurantResponse;
import rw.afriteck.pms.restaurant.dtos.TableMasterResponse;
import rw.afriteck.pms.restaurant.security.RestaurantPermissions;
import rw.afriteck.pms.restaurant.service.RestaurantService;
import rw.afriteck.pms.restaurant.service.TableMasterService;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.UiUser;

import java.util.*;

/**
 * Setup: the tables of a restaurant. Lists include inactive tables. A table that has an open bill cannot be
 * deactivated (the service refuses it). Uses {@code findByHotelBranchId}, which does not check the branch itself,
 * so the branch always comes from {@link SetupScope}.
 */
@Controller
@RequestMapping(SetupSupport.BASE + "/tables")
@RequiredArgsConstructor
class TableSetupController {

    private static final int MAX_BULK = 100;

    private final SetupScope scope;
    private final TableMasterService tables;
    private final RestaurantService restaurants;
    private final UiUser uiUser;

    @GetMapping
    @PreAuthorize(RestaurantPermissions.Has.SETUP_VIEW)
    String list(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                @RequestParam(required = false) UUID restaurantId, Model model) {
        SetupScope.Scope s = scope.resolve(me, branchId, restaurantId);
        model.addAttribute("scope", s);
        model.addAttribute("tables", s.restaurant() == null ? List.of() : tablesOf(s.branchId(), s.restaurantId()));
        model.addAttribute("canManage", uiUser.has(RestaurantPermissions.Code.SETUP_MANAGE));
        return "setup/tables";
    }

    @GetMapping("/new")
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String newForm(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                   @RequestParam(required = false) UUID restaurantId, Model model, RedirectAttributes redirect) {
        SetupScope.Scope s = scope.resolve(me, branchId, restaurantId);
        if (s.restaurant() == null) return noRestaurant(s, redirect);
        form(model, s, new TableForm(), new BulkTablesForm(), false);
        return "setup/table-form";
    }

    @PostMapping
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String create(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                  @RequestParam UUID restaurantId, @Valid @ModelAttribute("form") TableForm form, BindingResult result,
                  Model model, RedirectAttributes redirect) {
        SetupScope.Scope s = scope.resolve(me, branchId, restaurantId);
        SetupScope.requireRestaurant(s, restaurantId);
        List<TableMasterResponse> existing = tablesOf(s.branchId(), restaurantId);
        if (form.getTableNumber() != null && existing.stream()
                .anyMatch(t -> SetupSupport.sameName(t.tableNumber(), form.getTableNumber()))) {
            result.rejectValue("tableNumber", "setup.duplicate.name", "This table number already exists");
        }
        if (!result.hasErrors()) {
            try {
                tables.register(new CreateTableMasterRequest(form.getTableNumber(), form.getTableCapacity(), restaurantId));
                redirect.addFlashAttribute("flash", Flash.success("setup.table.created", form.getTableNumber()));
                return SetupSupport.redirect("/tables", s.branchId(), restaurantId);
            } catch (DataIntegrityViolationException e) {
                if (!SetupSupport.rejectDuplicate(e, result)) throw e;
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        form(model, s, form, new BulkTablesForm(), false);
        return "setup/table-form";
    }

    /** "Add several": T1..T12 in one go. Numbers that already exist are skipped and reported. */
    @PostMapping("/bulk")
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String bulk(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                @RequestParam UUID restaurantId, @Valid @ModelAttribute("bulk") BulkTablesForm bulk, BindingResult result,
                Model model, RedirectAttributes redirect) {
        SetupScope.Scope s = scope.resolve(me, branchId, restaurantId);
        SetupScope.requireRestaurant(s, restaurantId);

        if (!result.hasErrors() && bulk.getTo() < bulk.getFrom()) {
            result.rejectValue("to", "setup.table.bulk.order", "The last number must not be smaller than the first");
        }
        if (!result.hasErrors() && bulk.getTo() - bulk.getFrom() + 1 > MAX_BULK) {
            result.rejectValue("to", "setup.table.bulk.max", "At most " + MAX_BULK + " tables at a time");
        }
        if (result.hasErrors()) {
            form(model, s, new TableForm(), bulk, false);
            return "setup/table-form";
        }

        Set<String> taken = new HashSet<>();
        for (TableMasterResponse t : tablesOf(s.branchId(), restaurantId)) taken.add(t.tableNumber().toLowerCase(Locale.ROOT));

        int created = 0, skipped = 0;
        try {
            for (int n = bulk.getFrom(); n <= bulk.getTo(); n++) {
                String number = bulk.getPrefix() + n;
                if (!taken.add(number.toLowerCase(Locale.ROOT))) {
                    skipped++;
                    continue;
                }
                tables.register(new CreateTableMasterRequest(number, bulk.getCapacity(), restaurantId));
                created++;
            }
        } catch (BusinessException | DataIntegrityViolationException e) {
            redirect.addFlashAttribute("flash", Flash.errorText(created + " created, then stopped: " + e.getMessage()));
            return SetupSupport.redirect("/tables", s.branchId(), restaurantId);
        }
        redirect.addFlashAttribute("flash", Flash.success("setup.table.bulk.done", created, skipped));
        return SetupSupport.redirect("/tables", s.branchId(), restaurantId);
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String editForm(@PathVariable UUID id, Model model) {
        TableMasterResponse t = tables.findOne(id);                    // branch-checked by the service
        TableForm form = new TableForm();
        form.setTableNumber(t.tableNumber());
        form.setTableCapacity(t.tableCapacity());
        editModel(model, t, form);
        return "setup/table-form";
    }

    @PostMapping("/{id}")
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String update(@PathVariable UUID id, @Valid @ModelAttribute("form") TableForm form, BindingResult result,
                  Model model, RedirectAttributes redirect) {
        TableMasterResponse t = tables.findOne(id);
        RestaurantResponse r = restaurants.findOne(t.restaurantId());
        if (form.getTableNumber() != null && tablesOf(r.hotelBranchId(), r.id()).stream()
                .anyMatch(o -> !o.id().equals(id) && SetupSupport.sameName(o.tableNumber(), form.getTableNumber()))) {
            result.rejectValue("tableNumber", "setup.duplicate.name", "This table number already exists");
        }
        if (!result.hasErrors()) {
            try {
                tables.update(id, new CreateTableMasterRequest(form.getTableNumber(), form.getTableCapacity(), t.restaurantId()));
                redirect.addFlashAttribute("flash", Flash.success("common.saved"));
                return SetupSupport.redirect("/tables", r.hotelBranchId(), r.id());
            } catch (DataIntegrityViolationException e) {
                if (!SetupSupport.rejectDuplicate(e, result)) throw e;
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        editModel(model, t, form);
        return "setup/table-form";
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String activate(@PathVariable UUID id, Model model) {
        return row(tables.activate(id), model);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String deactivate(@PathVariable UUID id, Model model) {
        return row(tables.deactivate(id), model);
    }

    // ---------------------------------------------------------------------------------------------

    private List<TableMasterResponse> tablesOf(UUID branchId, UUID restaurantId) {
        return tables.findByHotelBranchId(branchId, PageRequest.of(0, 1000)).getContent().stream()
                .filter(t -> restaurantId.equals(t.restaurantId()))
                .sorted(Comparator.comparing(TableMasterResponse::tableNumber, SetupSupport.TABLE_ORDER))
                .toList();
    }

    private String row(TableMasterResponse t, Model model) {
        model.addAttribute("t", t);
        model.addAttribute("canManage", true);
        return "setup/tables :: row";
    }

    private void form(Model model, SetupScope.Scope s, TableForm form, BulkTablesForm bulk, boolean editing) {
        model.addAttribute("scope", s);
        model.addAttribute("form", form);
        model.addAttribute("bulk", bulk);
        model.addAttribute("editing", editing);
    }

    private void editModel(Model model, TableMasterResponse t, TableForm form) {
        RestaurantResponse r = restaurants.findOne(t.restaurantId());
        model.addAttribute("form", form);
        model.addAttribute("table", t);
        model.addAttribute("restaurant", r);
        model.addAttribute("editing", true);
    }

    private String noRestaurant(SetupScope.Scope s, RedirectAttributes redirect) {
        redirect.addFlashAttribute("flash", Flash.error(s.branch() == null ? "setup.pickBranch" : "setup.noRestaurant"));
        return SetupSupport.redirect("/restaurants", s.branchId(), null);
    }
}
