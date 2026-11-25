package rw.afriteck.pms.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rw.afriteck.pms.auth.model.Permission;
import rw.afriteck.pms.auth.model.Role;
import rw.afriteck.pms.auth.repository.PermissionRepo;
import rw.afriteck.pms.auth.repository.RoleRepo;
import rw.afriteck.pms.auth.security.DefaultRole;
import rw.afriteck.pms.auth.security.DefaultRoles;
import rw.afriteck.pms.auth.service.impl.DefaultRoleProvisioner;

import java.util.*;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DefaultRoleProvisionerTest {

    @Mock
    RoleRepo roleRepository;
    @Mock
    PermissionRepo permissionRepository;
    @InjectMocks
    DefaultRoleProvisioner provisioner;

    private final UUID hotelId = UUID.randomUUID();

    private Permission permission(String code) {
        Permission p = new Permission();
        p.setId(UUID.randomUUID());
        p.setCode(code);
        return p;
    }

    private List<Permission> fullCatalog() {
        Set<String> codes = DefaultRoles.ALL.stream()
                .filter(role -> !role.grantsEverything())
                .flatMap(role -> role.permissionCodes().stream())
                .collect(Collectors.toCollection(HashSet::new));
        codes.add("SOMETHING_ADDED_LATER");
        return codes.stream().map(this::permission).toList();
    }

    @Test
    void createsEveryDefaultRoleForANewHotel() {
        List<Permission> catalog = fullCatalog();
        when(permissionRepository.findAll()).thenReturn(catalog);
        when(roleRepository.findByHotelIdAndName(eq(hotelId), anyString())).thenReturn(Optional.empty());
        when(roleRepository.save(any(Role.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Role> roles = provisioner.ensureFor(hotelId);

        assertThat(roles.keySet()).containsExactlyElementsOf(
                DefaultRoles.ALL.stream().map(DefaultRole::name).toList());
        assertThat(roles.get("ADMIN").getPermissions()).hasSameSizeAs(catalog);
        assertThat(roles.get("WAITER").getPermissions()).extracting(Permission::getCode)
                .containsExactlyInAnyOrder("RESTAURANT_SETUP_VIEW", "RESTAURANT_ORDER_PLACE",
                        "RESTAURANT_BILL_VIEW", "RESTAURANT_BILL_REQUEST");
        assertThat(roles.values()).allMatch(role -> hotelId.equals(role.getHotelId()));
    }

    @Test
    void neverModifiesARoleTheHotelAlreadyHas() {
        when(permissionRepository.findAll()).thenReturn(fullCatalog());
        Role tailored = new Role();
        tailored.setName("WAITER");
        tailored.setPermissions(new HashSet<>(Set.of(permission("RESTAURANT_ORDER_PLACE"))));
        when(roleRepository.findByHotelIdAndName(hotelId, "WAITER")).thenReturn(Optional.of(tailored));
        when(roleRepository.findByHotelIdAndName(eq(hotelId), argThat(name -> !"WAITER".equals(name))))
                .thenReturn(Optional.empty());
        when(roleRepository.save(any(Role.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Role> roles = provisioner.ensureFor(hotelId);

        assertThat(roles.get("WAITER")).isSameAs(tailored);
        assertThat(tailored.getPermissions()).hasSize(1);
        verify(roleRepository, never()).save(tailored);
    }

    @Test
    void failsLoudlyWhenTheCatalogIsMissingAPermission() {
        List<Permission> incomplete = fullCatalog().stream()
                .filter(p -> !p.getCode().equals("POS_SALE_CREATE")).toList();
        when(permissionRepository.findAll()).thenReturn(incomplete);
        when(roleRepository.findByHotelIdAndName(eq(hotelId), anyString())).thenReturn(Optional.empty());
        lenient().when(roleRepository.save(any(Role.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> provisioner.ensureFor(hotelId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("POS_SALE_CREATE");
    }
}
