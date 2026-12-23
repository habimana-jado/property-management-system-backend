package rw.afriteck.pms.stock.internal.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import rw.afriteck.pms.common.exception.StockNotFoundException;
import rw.afriteck.pms.common.exception.StockRuleViolationException;
import rw.afriteck.pms.common.tenant.TenantContext;
import rw.afriteck.pms.stock.api.enums.EUnitGroup;
import rw.afriteck.pms.stock.api.setup.UnitCommand;
import rw.afriteck.pms.stock.api.setup.UnitView;
import rw.afriteck.pms.stock.internal.mapper.UnitMapper;
import rw.afriteck.pms.stock.internal.model.UnitOfMeasure;
import rw.afriteck.pms.stock.internal.repository.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Units are either shared system units or custom units owned by one hotel. */
@ExtendWith(MockitoExtension.class)
class CatalogSetupUnitsTest {

    @Mock UnitOfMeasureRepository units;
    @Mock StockCategoryRepository categories;
    @Mock StockItemRepository items;
    @Mock ItemPackagingRepository packagings;
    @Mock StockMovementRepository movements;
    @Mock StockBalanceRepository balances;
    @Mock RecipeLineRepository recipeLines;
    @Spy UnitMapper unitMapper = Mappers.getMapper(UnitMapper.class);
    @InjectMocks
    CatalogSetupServiceImpl service;

    private final UUID hotel = UUID.randomUUID();
    private final UUID otherHotel = UUID.randomUUID();

    @BeforeEach
    void tenant() { TenantContext.set(hotel); }

    @AfterEach
    void clear() { TenantContext.clear(); }

    private static UnitOfMeasure unit(String code, UUID owner, boolean active) {
        UnitOfMeasure u = new UnitOfMeasure();
        u.setId(UUID.randomUUID());
        u.setCode(code);
        u.setName(code);
        u.setUnitGroup(EUnitGroup.COUNT);
        u.setHotelId(owner);
        u.setActive(active);
        return u;
    }

    private static UnitCommand command(String code, EUnitGroup group, String factor) {
        return new UnitCommand(code, "Name", group, new BigDecimal(factor));
    }

    @Test
    void aHotelCreatesACustomUnitThatBelongsToIt() {
        when(units.codeTakenFor("SACK", hotel)).thenReturn(false);
        when(units.save(any())).thenAnswer(i -> i.getArgument(0));

        UnitView v = service.createUnit(command("sack", EUnitGroup.COUNT, "1"));

        assertThat(v.code()).isEqualTo("SACK");
        assertThat(v.system()).isFalse();
        assertThat(v.active()).isTrue();
    }

    @Test
    void aCodeAlreadyUsedBySystemOrByTheHotelIsRefused() {
        when(units.codeTakenFor("CRATE", hotel)).thenReturn(true);

        assertThatThrownBy(() -> service.createUnit(command("crate", EUnitGroup.COUNT, "1")))
                .isInstanceOf(StockRuleViolationException.class).hasMessageContaining("already exists");
        verify(units, never()).save(any());
    }

    @Test
    void aPlatformOperatorWithoutAHotelCreatesASystemUnit() {
        TenantContext.clear();
        when(units.existsByCodeAndHotelIdIsNull("SPOON")).thenReturn(false);
        when(units.save(any())).thenAnswer(i -> i.getArgument(0));

        UnitView v = service.createUnit(command("spoon", EUnitGroup.VOLUME, "15"));

        assertThat(v.system()).isTrue();
    }

    @Test
    void aCountUnitMustHaveAFactorOfOne() {
        when(units.codeTakenFor("DOZEN", hotel)).thenReturn(false);

        assertThatThrownBy(() -> service.createUnit(command("dozen", EUnitGroup.COUNT, "12")))
                .isInstanceOf(StockRuleViolationException.class).hasMessageContaining("factor of 1");
    }

    @Test
    void aHotelRenamesItsOwnUnitButNotASystemUnit() {
        UnitOfMeasure mine = unit("SACK", hotel, true);
        UnitOfMeasure system = unit("CRATE", null, true);
        when(units.findById(mine.getId())).thenReturn(Optional.of(mine));
        when(units.findById(system.getId())).thenReturn(Optional.of(system));

        assertThat(service.renameUnit(mine.getId(), " Big sack ").name()).isEqualTo("Big sack");
        assertThatThrownBy(() -> service.renameUnit(system.getId(), "Mine now"))
                .isInstanceOf(StockRuleViolationException.class).hasMessageContaining("platform");
    }

    @Test
    void aUnitOfAnotherHotelLooksLikeItDoesNotExist() {
        UnitOfMeasure foreign = unit("TIN", otherHotel, true);
        when(units.findById(foreign.getId())).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> service.renameUnit(foreign.getId(), "x")).isInstanceOf(StockNotFoundException.class);
        assertThatThrownBy(() -> service.setUnitActive(foreign.getId(), false)).isInstanceOf(StockNotFoundException.class);
    }

    @Test
    void onlyCustomUnitsCanBeDeactivatedAndReactivated() {
        UnitOfMeasure mine = unit("SACK", hotel, true);
        UnitOfMeasure system = unit("CRATE", null, true);
        when(units.findById(mine.getId())).thenReturn(Optional.of(mine));
        when(units.findById(system.getId())).thenReturn(Optional.of(system));

        assertThat(service.setUnitActive(mine.getId(), false).active()).isFalse();
        assertThat(service.setUnitActive(mine.getId(), true).active()).isTrue();
        assertThatThrownBy(() -> service.setUnitActive(system.getId(), false))
                .isInstanceOf(StockRuleViolationException.class).hasMessageContaining("cannot be deactivated");
    }

    @Test
    void thePickersOfferActiveUnitsOnlyWhileTheManagementPageShowsAll() {
        UnitOfMeasure active = unit("SACK", hotel, true);
        UnitOfMeasure hidden = unit("TIN", hotel, false);
        when(units.findVisible(hotel)).thenReturn(List.of(active, hidden));

        assertThat(service.units()).extracting(UnitView::code).containsExactly("SACK");
        assertThat(service.unitsIncludingInactive()).extracting(UnitView::code).containsExactly("SACK", "TIN");
    }

    @Test
    void aPlatformOperatorListsTheSystemUnits() {
        TenantContext.clear();
        when(units.findSystem()).thenReturn(List.of(unit("CRATE", null, true)));

        assertThat(service.units()).extracting(UnitView::system).containsExactly(true);
    }
}
