package rw.afriteck.pms.pos.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.domain.Page;
import jakarta.persistence.criteria.Predicate;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.exception.DuplicateResourceException;
import rw.afriteck.pms.common.exception.ResourceNotFoundException;
import rw.afriteck.pms.pos.dtos.*;
import rw.afriteck.pms.pos.mapper.POSProductMapper;
import rw.afriteck.pms.pos.model.POSProduct;
import rw.afriteck.pms.pos.model.POSProductCategory;
import rw.afriteck.pms.pos.repository.POSProductCategoryRepository;
import rw.afriteck.pms.pos.repository.POSProductRepository;
import rw.afriteck.pms.pos.service.POSProductService;
import rw.afriteck.pms.pos.service.ProductImageStorage;
import rw.afriteck.pms.stock.api.StockCatalogApi;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class POSProductServiceImpl implements POSProductService {

    private final POSProductRepository productRepo;
    private final POSProductCategoryRepository categoryRepo;
    private final POSProductMapper mapper;
    private final ProductImageStorage imageStorage;
    private final StockCatalogApi stockCatalogApi;
    private final PosBranchAccess branchAccess;

    private static final int SEARCH_RESULT_LIMIT = 20;

    @Override
    @Transactional
    public POSProductResponse create(CreatePOSProductRequest request) {

        branchAccess.requireBranch(request.hotelBranchId());

        stockCatalogApi.validateSaleMapping(request.trackInventory(), request.stockItemId(), null, false);

        if (productRepo.existsByHotelBranchIdAndSku(request.hotelBranchId(), request.sku())) {
            throw new DuplicateResourceException("POSProduct with SKU " + request.sku() + " already exists");
        }
        String barcode = normalizeBarcode(request.barcode());
        if (barcode != null && productRepo.existsByHotelBranchIdAndBarcode(request.hotelBranchId(), barcode)) {
            throw new DuplicateResourceException("POSProduct with barcode " + barcode + " already exists");
        }

        POSProductCategory category = categoryRepo.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("POSProductCategory", request.categoryId()));

        if (!category.getHotelBranchId().equals(request.hotelBranchId())) {
            throw new BusinessRuleViolationException("CATEGORY_BRANCH_MISMATCH",
                    "The category belongs to a different branch");
        }
        POSProduct entity = mapper.toEntity(request);
        entity.setCategory(category);
        entity.setStatus(ERecordStatus.ACTIVE);
        entity.setBarcode(barcode);                 // the mapper skips this field
        productRepo.save(entity);
        return mapper.toResponse(entity);
    }

    @Override
    @Transactional
    public POSProductResponse updateImage(UUID id, MultipartFile file) {
        POSProduct entity = getOrThrow(id);
        String storedPath = imageStorage.store(id, file);
        entity.setImageUrl(storedPath);
        return mapper.toResponse(entity);
    }

    @Override
    @Transactional
    public POSProductResponse update(UUID id, UpdatePOSProductRequest request) {
        POSProduct entity = getOrThrow(id);

        stockCatalogApi.validateSaleMapping(request.trackInventory(), request.stockItemId(), null, false);

        POSProductCategory category = categoryRepo.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("POSProductCategory", request.categoryId()));
        if (!category.getHotelBranchId().equals(entity.getHotelBranchId())) {
            throw new BusinessRuleViolationException("CATEGORY_BRANCH_MISMATCH",
                    "The category belongs to a different branch");
        }

        mapper.updateEntity(entity, request);
        entity.setCategory(category);
        return mapper.toResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<POSProductSummaryResponse> search(UUID hotelBranchId, String query) {
        branchAccess.require(hotelBranchId);

        if (query == null || query.isBlank()) {
            return List.of();
        }

        Pageable limit = PageRequest.of(0, SEARCH_RESULT_LIMIT);
        List<POSProduct> products = productRepo.findByHotelBranchIdAndStatusAndNameContainingIgnoreCase(
                hotelBranchId, ERecordStatus.ACTIVE, query.trim(), limit);

        return products.stream()
                .map(mapper::toSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<POSProductSummaryResponse> listForBrowse(UUID hotelBranchId, UUID categoryId) {
        branchAccess.require(hotelBranchId);

        List<POSProduct> products = categoryId != null
                ? productRepo.findByHotelBranchIdAndCategoryIdAndStatus(hotelBranchId, categoryId, ERecordStatus.ACTIVE)
                : productRepo.findByHotelBranchIdAndStatus(hotelBranchId, ERecordStatus.ACTIVE);

        return products.stream()
                .map(mapper::toSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<POSProductResponse> page(UUID hotelBranchId, UUID categoryId, String text, ERecordStatus status,
                                         Pageable pageable) {
        branchAccess.require(hotelBranchId);
        String needle = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);

        Specification<POSProduct> spec = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            where.add(cb.equal(root.get("hotelBranchId"), hotelBranchId));
            if (categoryId != null) {
                where.add(cb.equal(root.get("category").get("id"), categoryId));
            }
            if (status != null) {
                where.add(cb.equal(root.get("status"), status));
            }
            if (!needle.isEmpty()) {
                String like = "%" + needle.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                where.add(cb.or(
                        cb.like(cb.lower(root.<String>get("name")), like, '\\'),
                        cb.like(cb.lower(root.<String>get("sku")), like, '\\'),
                        cb.like(cb.lower(root.<String>get("barcode")), like, '\\')));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
        return productRepo.findAll(spec, pageable).map(mapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<POSProductResponse> findActiveByCode(UUID hotelBranchId, String code) {
        branchAccess.require(hotelBranchId);
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        String c = code.trim();
        return productRepo.findByHotelBranchIdAndBarcode(hotelBranchId, c)
                .or(() -> productRepo.findByHotelBranchIdAndSku(hotelBranchId, c))
                .filter(p -> p.getStatus() == ERecordStatus.ACTIVE)
                .map(mapper::toResponse);
    }

    @Override
    @Transactional
    public POSProductResponse updateBarcode(UUID id, String barcode) {
        POSProduct entity = getOrThrow(id);
        String normalized = normalizeBarcode(barcode);
        if (normalized != null && !normalized.equals(entity.getBarcode())
                && productRepo.existsByHotelBranchIdAndBarcode(entity.getHotelBranchId(), normalized)) {
            throw new DuplicateResourceException("POSProduct with barcode " + normalized + " already exists");
        }
        entity.setBarcode(normalized);
        return mapper.toResponse(entity);
    }

    private static String normalizeBarcode(String barcode) {
        return barcode == null || barcode.isBlank() ? null : barcode.trim();
    }

    @Override
    @Transactional(readOnly = true)
    public ImageStreamResult getImageStream(UUID id) {
        POSProduct entity = getOrThrow(id);
        if (entity.getImageUrl() == null) {
            throw new ResourceNotFoundException("Product image", id);
        }

        Path imagePath = Path.of(entity.getImageUrl());
        if (!Files.exists(imagePath)) {
            throw new ResourceNotFoundException("Product image", id);
        }

        Resource resource = new FileSystemResource(imagePath);
        String contentType = probeContentType(imagePath);

        return new ImageStreamResult(resource, contentType);
    }

    @Override
    @Transactional(readOnly = true)
    public POSProductResponse findById(UUID id) {
        return mapper.toResponse(getOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<POSProductResponse> findByHotelBranch(UUID hotelBranchId) {
        branchAccess.require(hotelBranchId);

        return productRepo.findByHotelBranchId(hotelBranchId).stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<POSProductResponse> findByHotelBranchAndCategory(UUID hotelBranchId, UUID categoryId) {
        branchAccess.require(hotelBranchId);

        return productRepo.findByHotelBranchIdAndCategoryId(hotelBranchId, categoryId).stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public POSProductResponse activate(UUID id) {
        POSProduct entity = getOrThrow(id);
        branchAccess.require(entity.getHotelBranchId());
        entity.setStatus(ERecordStatus.ACTIVE);
        return mapper.toResponse(entity);
    }

    @Override
    @Transactional
    public POSProductResponse deactivate(UUID id) {
        POSProduct entity = getOrThrow(id);
        branchAccess.require(entity.getHotelBranchId());
        entity.setStatus(ERecordStatus.INACTIVE);
        return mapper.toResponse(entity);
    }

    private POSProduct getOrThrow(UUID id) {
        POSProduct entity = productRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("POSProduct", id));
        branchAccess.require(entity.getHotelBranchId());
        return entity;
    }

    private String probeContentType(Path imagePath) {
        try {
            String detected = Files.probeContentType(imagePath);
            return detected != null ? detected : "application/octet-stream";
        } catch (IOException e) {
            return "application/octet-stream";
        }
    }
}
