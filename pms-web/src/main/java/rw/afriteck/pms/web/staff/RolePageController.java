package rw.afriteck.pms.web.staff;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rw.afriteck.pms.auth.dtos.CreateRoleRequest;
import rw.afriteck.pms.auth.dtos.PermissionResponse;
import rw.afriteck.pms.auth.dtos.RoleResponse;
import rw.afriteck.pms.auth.dtos.UpdateRolePermissionsRequest;
import rw.afriteck.pms.auth.helpers.PrivilegeRules;
import rw.afriteck.pms.auth.security.AuthPermissions;
import rw.afriteck.pms.auth.service.RoleService;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.common.exception.DuplicateResourceException;
import rw.afriteck.pms.common.exception.ForbiddenException;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.UiUser;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Roles of the hotel and the permissions each one carries. A role can only be given permissions the signed-in user
 * holds, a system-defined role (ADMIN) is read-only, and a role that is still assigned to staff cannot be deleted:
 * the service enforces all three.
 */
@Controller
@RequestMapping("/admin/roles")
@RequiredArgsConstructor
class RolePageController {

    /** Display order of the permission groups; any other prefix is shown under OTHER. */
    private static final List<String> GROUPS =
            List.of("RESTAURANT", "POS", "CREDIT", "STOCK", "EXPENSE", "STAFF", "HOTEL", "OTHER");

    private final RoleService roles;
    private final UiUser uiUser;

    public record PermOption(String code, String description, boolean grantable, boolean selected) {}

    public record PermGroup(String key, List<PermOption> options) {}

    // ---------------------------------------------------------------------------------------------- list

    @GetMapping
    @PreAuthorize(AuthPermissions.Has.ROLE_VIEW)
    String list(Model model) {
        model.addAttribute("roles", roles.getAllRoles().stream()
                .sorted(Comparator.comparing(RoleResponse::name, String.CASE_INSENSITIVE_ORDER)).toList());
        model.addAttribute("canManage", uiUser.has(AuthPermissions.Code.ROLE_MANAGE));
        return "roles/list";
    }

    // ---------------------------------------------------------------------------------------------- create

    @GetMapping("/new")
    @PreAuthorize(AuthPermissions.Has.ROLE_MANAGE)
    String newForm(Model model) {
        formModel(model, new RoleForm(), null, false);
        return "roles/form";
    }

    @PostMapping
    @PreAuthorize(AuthPermissions.Has.ROLE_MANAGE)
    String create(@Valid @ModelAttribute("form") RoleForm form, BindingResult result, Model model,
                  RedirectAttributes redirect) {
        if (form.getPermissionCodes().isEmpty()) {
            result.rejectValue("permissionCodes", "NotEmpty", "Choose at least one permission");
        }
        if (!result.hasErrors()) {
            try {
                roles.createRole(new CreateRoleRequest(form.getName(), form.getDescription(), form.getPermissionCodes()));
                redirect.addFlashAttribute("flash", Flash.success("roles.created", form.getName()));
                return "redirect:/admin/roles";
            } catch (DuplicateResourceException e) {
                result.rejectValue("name", "roles.duplicate", "A role with this name already exists");
            } catch (BusinessException | ForbiddenException e) {
                result.reject("roles.rule", e.getMessage());
            }
        }
        formModel(model, form, null, false);
        return "roles/form";
    }

    // ---------------------------------------------------------------------------------------------- edit

    @GetMapping("/{id}/edit")
    @PreAuthorize(AuthPermissions.Has.ROLE_VIEW)
    String edit(@PathVariable UUID id, Model model) {
        RoleResponse role = roles.getRole(id);
        RoleForm form = new RoleForm();
        form.setName(role.name());
        form.setDescription(role.description());
        form.setPermissionCodes(codes(role));
        formModel(model, form, role, locked(role));
        return "roles/form";
    }

    @PostMapping("/{id}")
    @PreAuthorize(AuthPermissions.Has.ROLE_MANAGE)
    String update(@PathVariable UUID id, @ModelAttribute("form") RoleForm form, Model model, RedirectAttributes redirect) {
        RoleResponse role = roles.getRole(id);
        try {
            if (form.getPermissionCodes().isEmpty()) {
                throw new IllegalArgumentException("Choose at least one permission");
            }
            roles.updateRolePermissions(id, new UpdateRolePermissionsRequest(form.getPermissionCodes()));
            redirect.addFlashAttribute("flash", Flash.success("common.saved"));
            return "redirect:/admin/roles";
        } catch (IllegalArgumentException | BusinessException | ForbiddenException e) {
            model.addAttribute("formError", e.getMessage());
        }
        formModel(model, form, role, locked(role));
        return "roles/form";
    }

    /** Deleting answers with an empty body so htmx removes the row; a refusal becomes a toast through the advice. */
    @PostMapping("/{id}/delete")
    @PreAuthorize(AuthPermissions.Has.ROLE_MANAGE)
    @ResponseBody
    ResponseEntity<String> delete(@PathVariable UUID id) {
        roles.deleteRole(id);
        return ResponseEntity.ok("");
    }

    // ---------------------------------------------------------------------------------------------- helpers

    /** Read-only when the role is system-defined, the user may not manage roles, or it holds permissions the user lacks. */
    private boolean locked(RoleResponse role) {
        return role.systemDefined() || !uiUser.has(AuthPermissions.Code.ROLE_MANAGE)
                || !PrivilegeRules.currentAuthorities().containsAll(codes(role));
    }

    private static Set<String> codes(RoleResponse role) {
        return role.permissions().stream().map(PermissionResponse::code).collect(Collectors.toCollection(HashSet::new));
    }

    private void formModel(Model model, RoleForm form, RoleResponse role, boolean locked) {
        Set<String> mine = PrivilegeRules.currentAuthorities();
        Map<String, List<PermOption>> grouped = new LinkedHashMap<>();
        GROUPS.forEach(g -> grouped.put(g, new ArrayList<>()));
        roles.getAllPermissions().stream()
                .sorted(Comparator.comparing(PermissionResponse::code))
                .forEach(p -> grouped.get(groupOf(p.code())).add(new PermOption(p.code(), p.description(),
                        mine.contains(p.code()), form.getPermissionCodes().contains(p.code()))));
        model.addAttribute("form", form);
        model.addAttribute("role", role);
        model.addAttribute("editing", role != null);
        model.addAttribute("locked", locked);
        model.addAttribute("groups", grouped.entrySet().stream().filter(e -> !e.getValue().isEmpty())
                .map(e -> new PermGroup(e.getKey(), e.getValue())).toList());
    }

    private static String groupOf(String code) {
        int i = code.indexOf('_');
        String prefix = i > 0 ? code.substring(0, i) : code;
        return GROUPS.contains(prefix) ? prefix : "OTHER";
    }
}
