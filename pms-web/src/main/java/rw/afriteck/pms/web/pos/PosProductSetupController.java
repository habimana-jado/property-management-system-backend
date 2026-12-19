package rw.afriteck.pms.web.pos;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.common.exception.DuplicateResourceException;
import rw.afriteck.pms.pos.dtos.CreatePOSProductRequest;
import rw.afriteck.pms.pos.dtos.POSProductCategoryResponse;
import rw.afriteck.pms.pos.dtos.POSProductResponse;
import rw.afriteck.pms.pos.dtos.UpdatePOSProductRequest;
import rw.afriteck.pms.pos.security.PosPermissions;
import rw.afriteck.pms.pos.service.POSProductCategoryService;
import rw.afriteck.pms.pos.service.POSProductService;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.PageView;
import rw.afriteck.pms.web.support.UiUser;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Setup of POS products: list with filters, create, edit (name, category, price, barcode, stock link, picture),
 * activate / deactivate. The SKU is fixed after creation. The stock item picker goes through {@link PosStockLinks}.
 */
@Controller
@RequestMapping(PosSetupController.BASE + "/products")
@RequiredArgsConstructor
class PosProductSetupController {

    private static final int PAGE_SIZE = 20;

    private final PosScope scope;
    private final POSProductService products;
    private final POSProductCategoryService categories;
    private final PosStockLinks stockLinks;
    private final UiUser uiUser;

    @GetMapping
    @PreAuthorize(PosAccess.CATALOG_ANY)
    String list(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                @RequestParam(required = false) String q, @RequestParam(required = false) UUID categoryId,
                @RequestParam(required = false) String status, @RequestParam(defaultValue = "0") int page, Model model) {
        PosScope.Scope s = scope.resolve(me, branchId);
        model.addAttribute("scope", s);
        model.addAttribute("canManage", uiUser.has(PosPermissions.Code.CATALOG_MANAGE));
        model.addAttribute("q", q);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("status", status);

        ERecordStatus wanted = "ACTIVE".equals(status) ? ERecordStatus.ACTIVE
                : "INACTIVE".equals(status) ? ERecordStatus.INACTIVE : null;
        List<POSProductCategoryResponse> cats = s.branch() == null ? List.of() : categoriesOf(s.branchId());
        model.addAttribute("categories", cats);
        model.addAttribute("page", PageView.of(s.branch() == null ? org.springframework.data.domain.Page.<POSProductResponse>empty()
                : products.page(s.branchId(), categoryId, q, wanted, PageRequest.of(Math.max(0, page), PAGE_SIZE, Sort.by("name"))), r -> r));
        return "pos/setup/products";
    }

    @GetMapping("/new")
    @PreAuthorize(PosPermissions.Has.CATALOG_MANAGE)
    String newForm(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                   Model model, RedirectAttributes redirect) {
        PosScope.Scope s = scope.resolve(me, branchId);
        if (s.branch() == null) {
            redirect.addFlashAttribute("flash", Flash.error("pos.setup.pickBranch"));
            return PosSetupController.redirect("/products", null);
        }
        List<POSProductCategoryResponse> cats = activeCategories(s.branchId());
        if (cats.isEmpty()) {
            redirect.addFlashAttribute("flash", Flash.error("pos.product.needCategory"));
            return PosSetupController.redirect("/categories", s.branchId());
        }
        formModel(model, s.branchId(), new PosProductForm(), cats, null);
        return "pos/setup/product-form";
    }

    @PostMapping
    @PreAuthorize(PosPermissions.Has.CATALOG_MANAGE)
    String create(@AuthenticationPrincipal StaffPrincipal me, @RequestParam UUID branchId,
                  @Valid @ModelAttribute("form") PosProductForm form, BindingResult result,
                  @RequestParam(value = "image", required = false) MultipartFile image,
                  Model model, RedirectAttributes redirect) {
        PosScope.Scope s = scope.resolve(me, branchId);
        PosScope.requireBranch(s, branchId);
        checkStockLink(form, result);
        if (!result.hasErrors()) {
            try {
                POSProductResponse created = products.create(new CreatePOSProductRequest(branchId, form.getCategoryId(),
                        form.getSku(), form.getName(), blankToNull(form.getBarcode()), form.getUnitPrice(),
                        form.isTrackInventory(), form.isTrackInventory() ? form.getStockItemId() : null));
                redirect.addFlashAttribute("flash", storeImage(created, image, Flash.success("pos.product.created", created.name())));
                return PosSetupController.redirect("/products", branchId);
            } catch (DuplicateResourceException e) {
                result.rejectValue(e.getMessage() != null && e.getMessage().toLowerCase().contains("barcode") ? "barcode" : "sku",
                        "pos.product.duplicate", e.getMessage());
            } catch (DataIntegrityViolationException | BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        formModel(model, branchId, form, activeCategories(branchId), null);
        return "pos/setup/product-form";
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize(PosPermissions.Has.CATALOG_MANAGE)
    String editForm(@PathVariable UUID id, Model model) {
        POSProductResponse p = products.findById(id);                         // branch-checked
        PosProductForm form = new PosProductForm();
        form.setCategoryId(p.categoryId());
        form.setSku(p.sku());
        form.setName(p.name());
        form.setBarcode(p.barcode());
        form.setUnitPrice(p.unitPrice());
        form.setTrackInventory(p.trackInventory());
        form.setStockItemId(p.stockItemId());
        formModel(model, p.hotelBranchId(), form, categoryChoices(p), p);
        return "pos/setup/product-form";
    }

    @PostMapping("/{id}")
    @PreAuthorize(PosPermissions.Has.CATALOG_MANAGE)
    String update(@PathVariable UUID id, @Valid @ModelAttribute("form") PosProductForm form, BindingResult result,
                  @RequestParam(value = "image", required = false) MultipartFile image,
                  Model model, RedirectAttributes redirect) {
        POSProductResponse current = products.findById(id);
        form.setSku(current.sku());                                             // fixed after creation
        checkStockLink(form, result);
        if (!result.hasErrors()) {
            try {
                products.update(id, new UpdatePOSProductRequest(form.getCategoryId(), form.getName(), form.getUnitPrice(),
                        form.isTrackInventory(), form.isTrackInventory() ? form.getStockItemId() : null));
                POSProductResponse saved = products.updateBarcode(id, form.getBarcode());
                redirect.addFlashAttribute("flash", storeImage(saved, image, Flash.success("common.saved")));
                return PosSetupController.redirect("/products", current.hotelBranchId());
            } catch (DuplicateResourceException e) {
                result.rejectValue("barcode", "pos.product.duplicate", e.getMessage());
            } catch (DataIntegrityViolationException | BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        formModel(model, current.hotelBranchId(), form, categoryChoices(current), current);
        return "pos/setup/product-form";
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize(PosPermissions.Has.CATALOG_MANAGE)
    String activate(@PathVariable UUID id, Model model) {
        return row(products.activate(id), model);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize(PosPermissions.Has.CATALOG_MANAGE)
    String deactivate(@PathVariable UUID id, Model model) {
        return row(products.deactivate(id), model);
    }

    /** {@code <option>} list for the stock item picker (typeahead; at most 30 entries). */
    @GetMapping("/stock-options")
    @PreAuthorize(PosPermissions.Has.CATALOG_MANAGE)
    String stockOptions(@RequestParam(required = false) String q, @RequestParam(required = false) UUID selected, Model model) {
        model.addAttribute("options", stockLinks.options(q));
        model.addAttribute("selected", selected);
        return "pos/setup/product-form :: stockOptions";
    }

    // ---------------------------------------------------------------------------------------------

    private String row(POSProductResponse p, Model model) {
        model.addAttribute("p", p);
        model.addAttribute("canManage", true);
        return "pos/setup/products :: row";
    }

    /** The product is already saved; a picture that cannot be stored must not undo that, so it only changes the message. */
    private Flash storeImage(POSProductResponse product, MultipartFile image, Flash okFlash) {
        if (image == null || image.isEmpty()) return okFlash;
        try {
            products.updateImage(product.id(), image);
            return okFlash;
        } catch (BusinessException e) {
            return Flash.errorText("The product was saved, but its picture was not: " + e.getMessage());
        } catch (RuntimeException e) {
            return Flash.error("pos.product.imageFailed");
        }
    }

    private static void checkStockLink(PosProductForm f, BindingResult result) {
        if (f.isTrackInventory() && f.getStockItemId() == null) {
            result.rejectValue("stockItemId", "pos.product.stockItem.required", "Choose the stock item this product sells");
        }
    }

    private void formModel(Model model, UUID branchId, PosProductForm form, List<POSProductCategoryResponse> cats,
                           POSProductResponse editing) {
        model.addAttribute("branchId", branchId);
        model.addAttribute("form", form);
        model.addAttribute("categories", cats);
        model.addAttribute("editing", editing);
        model.addAttribute("stockItemLabel", stockLinks.label(form.getStockItemId()));
    }

    /** Active categories, plus the product's own even when it has been deactivated, so editing never loses it. */
    private List<POSProductCategoryResponse> categoryChoices(POSProductResponse p) {
        return categoriesOf(p.hotelBranchId()).stream()
                .filter(c -> c.status() == ERecordStatus.ACTIVE || c.id().equals(p.categoryId())).toList();
    }

    private List<POSProductCategoryResponse> activeCategories(UUID branchId) {
        return categoriesOf(branchId).stream().filter(c -> c.status() == ERecordStatus.ACTIVE).toList();
    }

    private List<POSProductCategoryResponse> categoriesOf(UUID branchId) {
        return categories.findByHotelBranch(branchId).stream()
                .sorted(Comparator.comparing(POSProductCategoryResponse::categoryName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
