package rw.afriteck.pms.web.staff;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rw.afriteck.pms.auth.dtos.RoleResponse;
import rw.afriteck.pms.auth.dtos.StaffRegistrationRequest;
import rw.afriteck.pms.auth.dtos.StaffResponse;
import rw.afriteck.pms.auth.dtos.TemporaryPasswordResponse;
import rw.afriteck.pms.auth.dtos.UpdateStaffProfileRequest;
import rw.afriteck.pms.auth.helpers.PrivilegeRules;
import rw.afriteck.pms.auth.helpers.TemporaryPasswords;
import rw.afriteck.pms.auth.security.AuthPermissions;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.auth.service.RoleService;
import rw.afriteck.pms.auth.service.StaffService;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.exception.DuplicateResourceException;
import rw.afriteck.pms.common.exception.ForbiddenException;
import rw.afriteck.pms.common.security.BranchAccessGuard;
import rw.afriteck.pms.property.dtos.HotelBranchResponse;
import rw.afriteck.pms.property.service.HotelBranchService;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.Htmx;
import rw.afriteck.pms.web.support.UiUser;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Staff of the hotel: list, create, edit (profile, roles) and account actions. All rules (branch scope, no privilege
 * escalation, no self-changes, last administrator) are enforced by {@link StaffService}; this controller only shapes
 * the screens and hides what the user could not do anyway.
 * <p>
 * A temporary password is shown once, right after the redirect (flash attribute, no-store), and never logged.
 */
@Controller
@RequestMapping("/admin/staff")
@RequiredArgsConstructor
class StaffPageController {

    private final StaffService staff;
    private final RoleService roles;
    private final HotelBranchService branches;
    private final BranchAccessGuard guard;
    private final UiUser uiUser;

    public record RoleOption(UUID id, String name, String description, int permissionCount, boolean grantable) {}

    public record StaffRow(StaffResponse s, String branchName, boolean self) {}

    // ---------------------------------------------------------------------------------------------- list

    @GetMapping
    @PreAuthorize(AuthPermissions.Has.STAFF_VIEW)
    String list(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                @RequestParam(required = false) String q, @RequestParam(required = false) String status,
                Model model, HttpServletResponse response) {
        Map<UUID, String> names = branchNames();
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        List<StaffRow> rows = staff.listStaff(branchId).stream()
                .filter(s -> needle.isEmpty() || matches(s, needle))
                .filter(s -> !"ACTIVE".equals(status) || Boolean.TRUE.equals(s.accountEnabled()))
                .filter(s -> !"INACTIVE".equals(status) || !Boolean.TRUE.equals(s.accountEnabled()))
                .map(s -> row(s, names, me))
                .toList();
        model.addAttribute("rows", rows);
        model.addAttribute("branches", activeBranches(me));
        model.addAttribute("branchLocked", guard.restrictedBranchId().isPresent());
        model.addAttribute("branchId", branchId);
        model.addAttribute("q", q);
        model.addAttribute("status", status);
        model.addAttribute("canManage", uiUser.has(AuthPermissions.Code.STAFF_MANAGE));
        model.addAttribute("canReset", uiUser.has(AuthPermissions.Code.STAFF_PASSWORD_RESET));
        if (model.containsAttribute("credentials")) {
            response.setHeader("Cache-Control", "no-store");           // the temporary password must not be cached
        }
        return "staff/list";
    }

    // ---------------------------------------------------------------------------------------------- create

    @GetMapping("/new")
    @PreAuthorize(AuthPermissions.Has.STAFF_MANAGE)
    String newForm(@AuthenticationPrincipal StaffPrincipal me, Model model) {
        StaffForm form = new StaffForm();
        List<HotelBranchResponse> active = activeBranches(me);
        if (guard.restrictedBranchId().isPresent() || active.size() == 1) {
            form.setHotelBranchId(active.isEmpty() ? null : active.getFirst().id());
        }
        createModel(model, me, form);
        return "staff/form";
    }

    @PostMapping
    @PreAuthorize(AuthPermissions.Has.STAFF_MANAGE)
    String create(@AuthenticationPrincipal StaffPrincipal me, @Valid @ModelAttribute("form") StaffForm form,
                  BindingResult result, Model model, RedirectAttributes redirect) {
        guard.restrictedBranchId().ifPresent(form::setHotelBranchId);          // a branch-bound account only adds to its branch
        if (form.getRoleIds().isEmpty()) {
            result.rejectValue("roleIds", "NotEmpty", "Choose at least one role");
        }
        if (!result.hasErrors()) {
            boolean generated = form.getPassword() == null || form.getPassword().isBlank();
            String password = generated ? TemporaryPasswords.generate() : form.getPassword();
            try {
                StaffResponse created = staff.registerStaff(new StaffRegistrationRequest(form.getFirstName(),
                        form.getLastName(), form.getContactNumber(), form.getEmail(), form.getPosition(), form.getHireDate(),
                        form.getHotelBranchId(), form.getUsername(), password, form.getRoleIds()));
                if (generated) {
                    redirect.addFlashAttribute("credentials", new TemporaryPasswordResponse(created.username(), password));
                }
                redirect.addFlashAttribute("flash", Flash.success("staff.created", created.firstName() + " " + created.lastName()));
                return "redirect:/admin/staff";
            } catch (DuplicateResourceException e) {
                result.rejectValue("username", "staff.duplicate.username", "This username is already taken");
            } catch (BusinessRuleViolationException e) {
                if ("WEAK_PASSWORD".equals(e.getErrorCode())) {
                    result.rejectValue("password", "staff.weak.password", e.getMessage());
                } else {
                    result.reject("staff.rule", e.getMessage());
                }
            } catch (BusinessException | ForbiddenException e) {
                result.reject("staff.rule", e.getMessage());
            }
        }
        createModel(model, me, form);
        return "staff/form";
    }

    // ---------------------------------------------------------------------------------------------- edit

    @GetMapping("/{id}/edit")
    @PreAuthorize(AuthPermissions.Has.STAFF_VIEW)
    String edit(@AuthenticationPrincipal StaffPrincipal me, @PathVariable UUID id, Model model) {
        StaffResponse s = staff.getStaff(id);
        editModel(model, me, s, profileForm(s), rolesForm(s));
        return "staff/edit";
    }

    @PostMapping("/{id}/profile")
    @PreAuthorize(AuthPermissions.Has.STAFF_MANAGE)
    String updateProfile(@AuthenticationPrincipal StaffPrincipal me, @PathVariable UUID id,
                         @Valid @ModelAttribute("form") StaffProfileForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        StaffResponse s = staff.getStaff(id);
        guard.restrictedBranchId().ifPresent(form::setHotelBranchId);
        if (!result.hasErrors()) {
            try {
                staff.updateProfile(id, new UpdateStaffProfileRequest(form.getFirstName(), form.getLastName(),
                        form.getContactNumber(), form.getEmail(), form.getPosition(), form.getHireDate(), form.getHotelBranchId()));
                redirect.addFlashAttribute("flash", Flash.success("common.saved"));
                return "redirect:/admin/staff/" + id + "/edit";
            } catch (BusinessException | ForbiddenException e) {
                result.reject("staff.rule", e.getMessage());
            }
        }
        editModel(model, me, s, form, rolesForm(s));
        return "staff/edit";
    }

    @PostMapping("/{id}/roles")
    @PreAuthorize(AuthPermissions.Has.STAFF_MANAGE)
    String updateRoles(@PathVariable UUID id, @ModelAttribute("rolesForm") StaffRolesForm form, RedirectAttributes redirect) {
        try {
            staff.updateRoles(id, form.getRoleIds());
            redirect.addFlashAttribute("flash", Flash.success("staff.roles.saved"));
        } catch (BusinessException | ForbiddenException e) {
            redirect.addFlashAttribute("flash", Flash.errorText(e.getMessage()));
        }
        return "redirect:/admin/staff/" + id + "/edit";
    }

    // ---------------------------------------------------------------------------------------------- account actions

    @PostMapping("/{id}/enable")
    @PreAuthorize(AuthPermissions.Has.STAFF_MANAGE)
    String enable(@AuthenticationPrincipal StaffPrincipal me, @PathVariable UUID id, HttpServletRequest request,
                  Model model, RedirectAttributes redirect) {
        return toggle(me, id, true, request, model, redirect);
    }

    @PostMapping("/{id}/disable")
    @PreAuthorize(AuthPermissions.Has.STAFF_MANAGE)
    String disable(@AuthenticationPrincipal StaffPrincipal me, @PathVariable UUID id, HttpServletRequest request,
                   Model model, RedirectAttributes redirect) {
        return toggle(me, id, false, request, model, redirect);
    }

    @PostMapping("/{id}/reset-password")
    @PreAuthorize(AuthPermissions.Has.STAFF_PASSWORD_RESET)
    String resetPassword(@PathVariable UUID id, RedirectAttributes redirect) {
        try {
            redirect.addFlashAttribute("credentials", staff.resetPassword(id));
        } catch (BusinessException | ForbiddenException e) {
            redirect.addFlashAttribute("flash", Flash.errorText(e.getMessage()));
        }
        return "redirect:/admin/staff";
    }

    private String toggle(StaffPrincipal me, UUID id, boolean enabled, HttpServletRequest request, Model model,
                          RedirectAttributes redirect) {
        if (Htmx.isRequest(request)) {                       // the list row: a refusal becomes a toast through the advice
            StaffResponse s = staff.setAccountEnabled(id, enabled);
            model.addAttribute("row", row(s, branchNames(), me));
            model.addAttribute("canManage", true);
            model.addAttribute("canReset", uiUser.has(AuthPermissions.Code.STAFF_PASSWORD_RESET));
            return "staff/list :: row";
        }
        try {                                                // the edit page: plain post, message after the redirect
            staff.setAccountEnabled(id, enabled);
            redirect.addFlashAttribute("flash", Flash.success(enabled ? "staff.enabled" : "staff.disabled"));
        } catch (BusinessException | ForbiddenException e) {
            redirect.addFlashAttribute("flash", Flash.errorText(e.getMessage()));
        }
        return "redirect:/admin/staff/" + id + "/edit";
    }

    // ---------------------------------------------------------------------------------------------- helpers

    private void createModel(Model model, StaffPrincipal me, StaffForm form) {
        model.addAttribute("form", form);
        model.addAttribute("branches", activeBranches(me));
        model.addAttribute("branchLocked", guard.restrictedBranchId().isPresent());
        model.addAttribute("roleOptions", roleOptions());
    }

    private void editModel(Model model, StaffPrincipal me, StaffResponse s, StaffProfileForm profile, StaffRolesForm rolesForm) {
        List<RoleResponse> all = roles.getAllRoles();
        Set<String> targetPermissions = all.stream().filter(r -> s.roleNames().contains(r.name()))
                .flatMap(r -> r.permissions().stream()).map(p -> p.code()).collect(Collectors.toSet());
        boolean self = s.userId() != null && s.userId().equals(me.userId());
        boolean canTouch = !self && PrivilegeRules.currentAuthorities().containsAll(targetPermissions);

        model.addAttribute("form", profile);
        model.addAttribute("rolesForm", rolesForm);
        model.addAttribute("member", s);
        model.addAttribute("self", self);
        model.addAttribute("canTouch", canTouch);                 // false: yourself, or someone with privileges you lack
        model.addAttribute("canEditProfile", uiUser.has(AuthPermissions.Code.STAFF_MANAGE) && (self || canTouch));
        model.addAttribute("canManage", uiUser.has(AuthPermissions.Code.STAFF_MANAGE));
        model.addAttribute("canReset", uiUser.has(AuthPermissions.Code.STAFF_PASSWORD_RESET));
        model.addAttribute("branches", activeBranches(me));
        model.addAttribute("branchLocked", guard.restrictedBranchId().isPresent());
        model.addAttribute("roleOptions", roleOptions());
    }

    private StaffProfileForm profileForm(StaffResponse s) {
        StaffProfileForm f = new StaffProfileForm();
        f.setFirstName(s.firstName());
        f.setLastName(s.lastName());
        f.setContactNumber(s.contactNumber());
        f.setEmail(s.email());
        f.setPosition(s.position());
        f.setHireDate(s.hireDate());
        f.setHotelBranchId(s.hotelBranchId());
        return f;
    }

    /** The response carries role names; role names are unique per hotel, so they map back to ids. */
    private StaffRolesForm rolesForm(StaffResponse s) {
        StaffRolesForm f = new StaffRolesForm();
        f.setRoleIds(roles.getAllRoles().stream().filter(r -> s.roleNames().contains(r.name()))
                .map(RoleResponse::id).collect(Collectors.toCollection(HashSet::new)));
        return f;
    }

    private List<RoleOption> roleOptions() {
        Set<String> mine = PrivilegeRules.currentAuthorities();
        return roles.getAllRoles().stream()
                .sorted(Comparator.comparing(RoleResponse::name, String.CASE_INSENSITIVE_ORDER))
                .map(r -> new RoleOption(r.id(), r.name(), r.description(), r.permissions().size(),
                        mine.containsAll(r.permissions().stream().map(p -> p.code()).collect(Collectors.toSet()))))
                .toList();
    }

    private List<HotelBranchResponse> activeBranches(StaffPrincipal me) {
        Optional<UUID> locked = guard.restrictedBranchId();
        return branches.findByHotelAndActive(me.hotelId(), PageRequest.of(0, 100)).getContent().stream()
                .filter(b -> locked.isEmpty() || b.id().equals(locked.get()))
                .sorted(Comparator.comparing(HotelBranchResponse::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private Map<UUID, String> branchNames() {
        Map<UUID, String> names = new HashMap<>();
        branches.findAll(PageRequest.of(0, 100)).getContent().forEach(b -> names.put(b.id(), b.name()));
        return names;
    }

    private static StaffRow row(StaffResponse s, Map<UUID, String> names, StaffPrincipal me) {
        return new StaffRow(s, s.hotelBranchId() == null ? null : names.get(s.hotelBranchId()),
                s.userId() != null && s.userId().equals(me.userId()));
    }

    private static boolean matches(StaffResponse s, String needle) {
        return Stream.of(s.firstName(), s.lastName(), s.username(), s.position(), s.email())
                .anyMatch(v -> v != null && v.toLowerCase(Locale.ROOT).contains(needle));
    }
}
