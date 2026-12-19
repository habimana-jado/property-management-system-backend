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
import rw.afriteck.pms.stock.api.StructureSetupApi;
import rw.afriteck.pms.stock.api.enums.EStoreType;
import rw.afriteck.pms.stock.api.setup.StoreCommand;
import rw.afriteck.pms.stock.api.setup.StoreView;
import rw.afriteck.pms.stock.web.security.StockPermissions;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.UiUser;

import java.util.List;
import java.util.UUID;

/**
 * Stores and the negative-stock setting of one branch. A branch-bound account works on its own branch; a hotel-wide
 * account picks a branch (see StockScopeInterceptor, which also hands the choice to the stock services).
 */
@Controller
@RequestMapping("/stock/stores")
@RequiredArgsConstructor
class StockStoreController {

    private final StructureSetupApi structure;
    private final UiUser uiUser;

    @GetMapping
    @PreAuthorize(StockPermissions.Has.VIEW)
    String list(@RequestAttribute(StockScopeInterceptor.ATTR) StockScope scope, Model model) {
        boolean branchBound = scope.hasBranch();
        model.addAttribute("stockScope", scope);
        model.addAttribute("branchBound", branchBound);
        model.addAttribute("stores", branchBound ? structure.stores(true) : List.of());
        model.addAttribute("settings", branchBound ? structure.branchSettings() : null);
        model.addAttribute("canManage", branchBound && uiUser.has(StockPermissions.Code.STORE_MANAGE));
        model.addAttribute("canSettings", branchBound && uiUser.has(StockPermissions.Code.SETTINGS_MANAGE));
        return "stock/stores";
    }

    @GetMapping("/new")
    @PreAuthorize(StockPermissions.Has.STORE_MANAGE)
    String newForm(Model model) {
        formModel(model, new StoreForm(), null);
        return "stock/store-form";
    }

    @PostMapping
    @PreAuthorize(StockPermissions.Has.STORE_MANAGE)
    String create(@Valid @ModelAttribute("form") StoreForm form, BindingResult result, Model model, RedirectAttributes redirect) {
        if (form.getCode() == null || form.getCode().isBlank()) result.rejectValue("code", "stock.code.required", "Enter a code");
        if (form.getStoreType() == null) result.rejectValue("storeType", "stock.code.required", "Choose a type");
        if (!result.hasErrors()) {
            try {
                structure.createStore(new StoreCommand(form.getCode(), form.getName(), form.getStoreType()));
                redirect.addFlashAttribute("flash", Flash.success("stock.store.created", form.getName()));
                return "redirect:/stock/stores";
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        formModel(model, form, null);
        return "stock/store-form";
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize(StockPermissions.Has.STORE_MANAGE)
    String editForm(@PathVariable UUID id, Model model) {
        StoreView s = find(id);
        StoreForm form = new StoreForm();
        form.setCode(s.code());
        form.setName(s.name());
        form.setStoreType(s.storeType());
        formModel(model, form, s);
        return "stock/store-form";
    }

    @PostMapping("/{id}")
    @PreAuthorize(StockPermissions.Has.STORE_MANAGE)
    String rename(@PathVariable UUID id, @Valid @ModelAttribute("form") StoreForm form, BindingResult result,
                  Model model, RedirectAttributes redirect) {
        StoreView s = find(id);
        if (!result.hasErrors()) {
            try {
                structure.renameStore(id, form.getName());
                redirect.addFlashAttribute("flash", Flash.success("common.saved"));
                return "redirect:/stock/stores";
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        form.setCode(s.code());
        form.setStoreType(s.storeType());
        formModel(model, form, s);
        return "stock/store-form";
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize(StockPermissions.Has.STORE_MANAGE)
    String activate(@PathVariable UUID id, Model model) {
        structure.setStoreActive(id, true);
        return row(id, model);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize(StockPermissions.Has.STORE_MANAGE)
    String deactivate(@PathVariable UUID id, Model model) {
        structure.setStoreActive(id, false);        // refused by the service while stock, outlets or a stocktake remain
        return row(id, model);
    }

    @PostMapping("/settings")
    @PreAuthorize(StockPermissions.Has.SETTINGS_MANAGE)
    String settings(@RequestParam(defaultValue = "false") boolean allowNegativeStock, RedirectAttributes redirect) {
        structure.updateBranchSettings(allowNegativeStock);
        redirect.addFlashAttribute("flash", Flash.success("common.saved"));
        return "redirect:/stock/stores";
    }

    private StoreView find(UUID id) {
        return structure.stores(true).stream().filter(s -> s.id().equals(id)).findFirst()
                .orElseThrow(() -> new StockNotFoundException("Store not found"));
    }

    private String row(UUID id, Model model) {
        model.addAttribute("s", find(id));
        model.addAttribute("canManage", true);
        return "stock/stores :: row";
    }

    private void formModel(Model model, StoreForm form, StoreView editing) {
        model.addAttribute("form", form);
        model.addAttribute("store", editing);
        model.addAttribute("editing", editing != null);
        model.addAttribute("types", EStoreType.values());
    }
}
