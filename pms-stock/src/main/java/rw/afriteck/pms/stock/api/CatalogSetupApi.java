package rw.afriteck.pms.stock.api;

import rw.afriteck.pms.stock.api.query.ItemSearch;
import rw.afriteck.pms.stock.api.setup.*;
import rw.afriteck.pms.stock.api.view.PageResult;

import java.util.List;
import java.util.UUID;

public interface CatalogSetupApi {
    /** The units to offer for new items, packaging and recipe lines: system units and the hotel's own, active only. */
    List<UnitView> units();
    /** The same including deactivated units (for the units management page). */
    List<UnitView> unitsIncludingInactive();
    /** A hotel creates a custom unit of its own; a platform operator (no hotel) creates a system unit shared by all. */
    UnitView createUnit(UnitCommand command);
    /** Only the name changes. A hotel can rename its own units; system units only by a platform operator. */
    UnitView renameUnit(UUID id, String name);
    /** Hides or shows a custom unit of the hotel. System units cannot be deactivated. */
    UnitView setUnitActive(UUID id, boolean active);

    List<CategoryView> categories(boolean includeInactive);
    CategoryView createCategory(CategoryCommand command);
    CategoryView updateCategory(UUID id, CategoryUpdateCommand command);
    void setCategoryActive(UUID id, boolean active);

    PageResult<ItemView> searchItems(ItemSearch search, int page, int size);
    ItemView item(UUID id);
    ItemView createItem(ItemCommand command);
    ItemView updateItem(UUID id, ItemUpdateCommand command);
    void setItemActive(UUID id, boolean active);
    ItemView putPackaging(UUID itemId, PackagingCommand command);
    ItemView removePackaging(UUID itemId, UUID unitId);
}

