package rw.afriteck.pms.auth.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rw.afriteck.pms.auth.model.Permission;
import rw.afriteck.pms.auth.model.Role;
import rw.afriteck.pms.auth.repository.PermissionRepo;
import rw.afriteck.pms.auth.repository.RoleRepo;
import rw.afriteck.pms.auth.security.DefaultRole;
import rw.afriteck.pms.auth.security.DefaultRoles;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class DefaultRoleProvisioner {

    private final RoleRepo roleRepository;
    private final PermissionRepo permissionRepository;

    /** Creates the default roles a hotel is missing. Existing roles are never changed: the hotel may have tailored them. */
    @Transactional
    public Map<String, Role> ensureFor(UUID hotelId) {
        List<Permission> catalog = permissionRepository.findAll();
        Map<String, Permission> byCode = catalog.stream()
                .collect(Collectors.toMap(Permission::getCode, Function.identity()));

        Map<String, Role> roles = new LinkedHashMap<>();
        for (DefaultRole template : DefaultRoles.ALL) {
            Role role = roleRepository.findByHotelIdAndName(hotelId, template.name())
                    .orElseGet(() -> roleRepository.save(build(hotelId, template, catalog, byCode)));
            roles.put(template.name(), role);
        }
        return roles;
    }

    private Role build(UUID hotelId, DefaultRole template, List<Permission> catalog, Map<String, Permission> byCode) {
        Set<Permission> permissions;
        if (template.grantsEverything()) {
            permissions = new HashSet<>(catalog);
        } else {
            List<String> missing = template.permissionCodes().stream()
                    .filter(code -> !byCode.containsKey(code)).sorted().toList();
            if (!missing.isEmpty()) {
                throw new IllegalStateException("The permission catalog is missing " + missing
                        + ", required by role " + template.name() + ". Has R__permissions.sql been applied?");
            }
            permissions = template.permissionCodes().stream().map(byCode::get).collect(Collectors.toSet());
        }

        Role role = new Role();
        role.setHotelId(hotelId);
        role.setName(template.name());
        role.setDescription(template.description());
        role.setSystemDefined(template.systemDefined());
        role.setPermissions(permissions);
        return role;
    }
}
