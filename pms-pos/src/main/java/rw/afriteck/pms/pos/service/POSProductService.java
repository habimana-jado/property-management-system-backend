package rw.afriteck.pms.pos.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.pos.dtos.*;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface POSProductService {

    POSProductResponse create(CreatePOSProductRequest request);

    POSProductResponse update(UUID id, UpdatePOSProductRequest request);

    POSProductResponse updateImage(UUID id, MultipartFile file);

    POSProductResponse findById(UUID id);

    List<POSProductResponse> findByHotelBranch(UUID hotelBranchId);

    List<POSProductResponse> findByHotelBranchAndCategory(UUID hotelBranchId, UUID categoryId);

    List<POSProductSummaryResponse> search(UUID hotelBranchId, String query);

    List<POSProductSummaryResponse> listForBrowse(UUID hotelBranchId, UUID categoryId);

    /**
     * One page of a branch's products, name order. Filters are optional: a category, a text matched against name, SKU
     * and barcode, and a status (null = active and inactive).
     */
    Page<POSProductResponse> page(UUID hotelBranchId, UUID categoryId, String text, ERecordStatus status, Pageable pageable);

    /** The active product whose barcode (or, failing that, SKU) is exactly {@code code}; used by barcode scanners. */
    Optional<POSProductResponse> findActiveByCode(UUID hotelBranchId, String code);

    /** Sets or clears (blank) the barcode of a product. Refused when another product of the branch already has it. */
    POSProductResponse updateBarcode(UUID id, String barcode);

    ImageStreamResult getImageStream(UUID id);

    POSProductResponse activate(UUID id);

    POSProductResponse deactivate(UUID id);
}
