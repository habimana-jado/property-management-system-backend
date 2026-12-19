package rw.afriteck.pms.stock.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;
import rw.afriteck.pms.common.exception.ForbiddenException;
import rw.afriteck.pms.common.security.CurrentUserService;
import rw.afriteck.pms.common.tenant.HotelDirectory;
import rw.afriteck.pms.common.tenant.TenantContext;
import rw.afriteck.pms.property.model.HotelBranch;
import rw.afriteck.pms.stock.api.StockBranchSelection;
import rw.afriteck.pms.stock.internal.model.Store;

@ExtendWith(MockitoExtension.class)
class BranchGuardTest {

    @Mock CurrentUserService currentUser;
    @Mock ObjectProvider<HotelDirectory> hotels;
    @Mock HotelDirectory directory;

    private final UUID hotelId = UUID.randomUUID();
    private BranchGuard guard;

    @BeforeEach
    void setUp() {
        TenantContext.set(hotelId);
        lenient().when(hotels.getIfAvailable()).thenReturn(directory);
        guard = new BranchGuard(currentUser, hotels);
    }

    @AfterEach
    void tearDown() {
        StockBranchSelection.clear();
        TenantContext.clear();
    }

    @Test
    void acceptsOnlyStoresOfTheCallersBranch() {
        UUID mine = UUID.randomUUID();
        when(currentUser.requireCurrentHotelBranchId()).thenReturn(mine);

        assertThat(guard.currentBranchId()).isEqualTo(mine);
        assertThat(guard.inCurrentBranch(storeIn(mine))).isTrue();
        assertThat(guard.inCurrentBranch(storeIn(UUID.randomUUID()))).isFalse();
    }

    @Test
    void refusesAnAccountWithNoBranchAndNoSelection() {
        when(currentUser.requireCurrentHotelBranchId()).thenReturn(null);

        assertThatThrownBy(guard::currentBranchId).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> guard.inCurrentBranch(storeIn(UUID.randomUUID())))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void aBranchBoundAccountIgnoresAnySelection() {
        UUID mine = UUID.randomUUID();
        when(currentUser.requireCurrentHotelBranchId()).thenReturn(mine);
        StockBranchSelection.select(UUID.randomUUID());

        assertThat(guard.currentBranchId()).isEqualTo(mine);
    }

    @Test
    void aHotelWideAccountMayWorkOnTheSelectedBranchOfItsHotel() {
        UUID chosen = UUID.randomUUID();
        when(currentUser.requireCurrentHotelBranchId()).thenReturn(null);
        when(directory.branchBelongsToHotel(chosen, hotelId)).thenReturn(true);
        StockBranchSelection.select(chosen);

        assertThat(guard.currentBranchId()).isEqualTo(chosen);
        assertThat(guard.inCurrentBranch(storeIn(chosen))).isTrue();
        assertThat(guard.inCurrentBranch(storeIn(UUID.randomUUID()))).isFalse();
    }

    @Test
    void aSelectedBranchOfAnotherHotelIsRefused() {
        UUID foreign = UUID.randomUUID();
        when(currentUser.requireCurrentHotelBranchId()).thenReturn(null);
        when(directory.branchBelongsToHotel(foreign, hotelId)).thenReturn(false);
        StockBranchSelection.select(foreign);

        assertThatThrownBy(guard::currentBranchId).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void withoutAHotelRegistryASelectionIsNeverHonoured() {
        when(currentUser.requireCurrentHotelBranchId()).thenReturn(null);
        when(hotels.getIfAvailable()).thenReturn(null);
        StockBranchSelection.select(UUID.randomUUID());

        assertThatThrownBy(guard::currentBranchId).isInstanceOf(ForbiddenException.class);
    }

    private static Store storeIn(UUID branchId) {
        HotelBranch b = new HotelBranch();
        ReflectionTestUtils.setField(b, "id", branchId);
        Store s = new Store();
        s.setBranch(b);
        return s;
    }
}
