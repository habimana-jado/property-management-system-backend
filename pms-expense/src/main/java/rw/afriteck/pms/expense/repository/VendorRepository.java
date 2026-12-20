package rw.afriteck.pms.expense.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.expense.model.Vendor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VendorRepository extends JpaRepository<Vendor, UUID> {

    boolean existsByNameIgnoreCase(String name);

    Optional<Vendor> findByNameIgnoreCase(String name);

    Page<Vendor> findByStatus(ERecordStatus status, Pageable pageable);

    Page<Vendor> findByNameContainingIgnoreCase(String keyword, Pageable pageable);

    Page<Vendor> findByStatusAndNameContainingIgnoreCase(ERecordStatus status, String keyword, Pageable pageable);

    List<Vendor> findTop20ByStatusAndNameContainingIgnoreCaseOrderByNameAsc(ERecordStatus status, String keyword);
}
