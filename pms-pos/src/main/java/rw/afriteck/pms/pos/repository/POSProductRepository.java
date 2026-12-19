package rw.afriteck.pms.pos.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.pos.model.POSProduct;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface POSProductRepository extends JpaRepository<POSProduct, UUID>, JpaSpecificationExecutor<POSProduct> {

    Optional<POSProduct> findByHotelBranchIdAndSku(UUID hotelBranchId, String sku);

    List<POSProduct> findByHotelBranchIdAndStatusAndNameContainingIgnoreCase(
            UUID hotelBranchId, ERecordStatus status, String name, Pageable pageable);

    Optional<POSProduct> findByHotelBranchIdAndBarcode(UUID hotelBranchId, String barcode);

    boolean existsByHotelBranchIdAndSku(UUID hotelBranchId, String sku);

    boolean existsByHotelBranchIdAndBarcode(UUID hotelBranchId, String barcode);

    List<POSProduct> findByHotelBranchId(UUID hotelBranchId);

    List<POSProduct> findByHotelBranchIdAndCategoryId(UUID hotelBranchId, UUID categoryId);

    List<POSProduct> findByHotelBranchIdAndStatus(UUID hotelBranchId, ERecordStatus status);

    List<POSProduct> findByHotelBranchIdAndCategoryIdAndStatus(UUID hotelBranchId, UUID categoryId, ERecordStatus status);
}
