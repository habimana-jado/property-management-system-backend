package rw.afriteck.pms.web.stock;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.common.exception.StockNotFoundException;
import rw.afriteck.pms.stock.api.CatalogSetupApi;
import rw.afriteck.pms.stock.api.enums.EUnitGroup;
import rw.afriteck.pms.stock.api.setup.UnitCommand;
import rw.afriteck.pms.stock.api.setup.UnitView;
import rw.afriteck.pms.stock.web.security.StockPermissions;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.UiUser;

import java.util.UUID;

/**
 * Units of measure. System units (shared by every hotel) are listed read-only; a hotel adds its own units here
 * (a sack, a tin, a tablespoon...). A custom unit can be renamed and hidden but its group and factor never change,
 * because every stored quantity depends on them. The stock service decides what a caller may touch.
 */
@Controller
@RequestMapping("/stock/units")
@RequiredArgsConstructor
class StockUnitController {

    private final CatalogSetupApi catalog;
    private final UiUser uiUser;

    @GetMapping
    @PreAuthorize(StockPermissions.Has.CATALOG_VIEW)
    String list(Model model) {
        model.addAttribute("units", catalog.unitsIncludingInactive());
        model.addAttribute("canManage", uiUser.has(StockPermissions.Code.CATALOG_MANAGE));
        return "stock/units";
    }

    @GetMapping("/new")
    @PreAuthorize(StockPermissions.Has.CATALOG_MANAGE)
    String newForm(Model model) {
        formModel(model, new StockUnitForm(), null);
        return "stock/unit-form";
    }

    @PostMapping
    @PreAuthorize(StockPermissions.Has.CATALOG_MANAGE)
    String create(@Valid @ModelAttribute("form") StockUnitForm form, BindingResult result, Model model, RedirectAttributes ra) {
        if (form.getCode() == null || form.getCode().isBlank()) result.rejectValue("code", "stock.code.required", "Enter a code");
        if (form.getUnitGroup() == null) result.rejectValue("unitGroup", "stock.code.required", "Choose a group");
        if (!result.hasErrors()) {
            try {
                UnitView created = catalog.createUnit(new UnitCommand(form.getCode(), form.getName(), form.getUnitGroup(), form.getFactorToGroupBase()));
                ra.addFlashAttribute("flash", Flash.success("stock.unit.created", created.code()));
                return "redirect:/stock/units";
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        formModel(model, form, null);
        return "stock/unit-form";
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize(StockPermissions.Has.CATALOG_MANAGE)
    String editForm(@PathVariable UUID id, Model model) {
        UnitView u = find(id);
        StockUnitForm form = new StockUnitForm();
        form.setCode(u.code());
        form.setName(u.name());
        form.setUnitGroup(u.unitGroup());
        form.setFactorToGroupBase(u.factorToGroupBase());
        formModel(model, form, u);
        return "stock/unit-form";
    }

    @PostMapping("/{id}")
    @PreAuthorize(StockPermissions.Has.CATALOG_MANAGE)
    String rename(@PathVariable UUID id, @Valid @ModelAttribute("form") StockUnitForm form, BindingResult result,
                  Model model, RedirectAttributes ra) {
        UnitView current = find(id);
        if (!result.hasErrors()) {
            try {
                catalog.renameUnit(id, form.getName());
                ra.addFlashAttribute("flash", Flash.success("common.saved"));
                return "redirect:/stock/units";
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        form.setCode(current.code());
        form.setUnitGroup(current.unitGroup());
        form.setFactorToGroupBase(current.factorToGroupBase());
        formModel(model, form, current);
        return "stock/unit-form";
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize(StockPermissions.Has.CATALOG_MANAGE)
    String activate(@PathVariable UUID id, Model model) {
        catalog.setUnitActive(id, true);
        return row(id, model);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize(StockPermissions.Has.CATALOG_MANAGE)
    String deactivate(@PathVariable UUID id, Model model) {
        catalog.setUnitActive(id, false);
        return row(id, model);
    }

    private UnitView find(UUID id) {
        return catalog.unitsIncludingInactive().stream().filter(u -> u.id().equals(id)).findFirst()
                .orElseThrow(() -> new StockNotFoundException("Unit not found"));
    }

    private String row(UUID id, Model model) {
        model.addAttribute("u", find(id));
        model.addAttribute("canManage", true);
        return "stock/units :: row";
    }

    private void formModel(Model model, StockUnitForm form, UnitView editing) {
        model.addAttribute("form", form);
        model.addAttribute("unit", editing);
        model.addAttribute("editing", editing != null);
        model.addAttribute("groups", EUnitGroup.values());
    }
}
