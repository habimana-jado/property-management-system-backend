package rw.afriteck.pms.expense.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.exception.DuplicateResourceException;
import rw.afriteck.pms.common.exception.ResourceNotFoundException;
import rw.afriteck.pms.common.tenant.TenantContext;
import rw.afriteck.pms.expense.dtos.CreateVendorRequest;
import rw.afriteck.pms.expense.dtos.VendorResponse;
import rw.afriteck.pms.expense.model.Vendor;
import rw.afriteck.pms.expense.repository.VendorRepository;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class VendorService {

    private final VendorRepository vendorRepo;

    @Transactional
    public VendorResponse create(CreateVendorRequest request) {
        TenantContext.require();
        String name = request.name().trim();
        if (vendorRepo.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("A vendor with this name already exists: " + name);
        }
        Vendor vendor = new Vendor();
        apply(vendor, request, name);
        return toResponse(vendorRepo.save(vendor));
    }

    @Transactional
    public VendorResponse update(UUID id, CreateVendorRequest request) {
        Vendor vendor = find(id);
        String name = request.name().trim();
        if (vendorRepo.findByNameIgnoreCase(name).filter(other -> !other.getId().equals(id)).isPresent()) {
            throw new DuplicateResourceException("A vendor with this name already exists: " + name);
        }
        apply(vendor, request, name);
        return toResponse(vendor);   // managed entity: dirty checking persists it
    }

    @Transactional(readOnly = true)
    public VendorResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Transactional(readOnly = true)
    public Page<VendorResponse> list(Pageable pageable) {
        return vendorRepo.findByStatus(ERecordStatus.ACTIVE, pageable).map(VendorService::toResponse);
    }

    /** Vendors for the setup list: inactive ones too (so they can be switched back on), optional name filter and status. */
    @Transactional(readOnly = true)
    public Page<VendorResponse> page(String keyword, ERecordStatus status, Pageable pageable) {
        String term = keyword == null ? "" : keyword.trim();
        Page<Vendor> page = status == null
                ? vendorRepo.findByNameContainingIgnoreCase(term, pageable)
                : vendorRepo.findByStatusAndNameContainingIgnoreCase(status, term, pageable);
        return page.map(VendorService::toResponse);
    }

    /** For the vendor drop-down when entering a bill. */
    @Transactional(readOnly = true)
    public List<VendorResponse> search(String keyword) {
        String term = keyword == null ? "" : keyword.trim();
        return vendorRepo.findTop20ByStatusAndNameContainingIgnoreCaseOrderByNameAsc(ERecordStatus.ACTIVE, term)
                .stream().map(VendorService::toResponse).toList();
    }

    @Transactional
    public VendorResponse activate(UUID id) {
        Vendor vendor = find(id);
        vendor.setStatus(ERecordStatus.ACTIVE);
        return toResponse(vendor);
    }

    @Transactional
    public VendorResponse deactivate(UUID id) {
        Vendor vendor = find(id);
        vendor.setStatus(ERecordStatus.INACTIVE);
        return toResponse(vendor);
    }

    private Vendor find(UUID id) {
        return vendorRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Vendor", id));
    }

    private static void apply(Vendor vendor, CreateVendorRequest request, String name) {
        vendor.setName(name);
        vendor.setPhone(blankToNull(request.phone()));
        vendor.setEmail(blankToNull(request.email()));
        vendor.setTinNumber(blankToNull(request.tinNumber()));
        vendor.setAddress(blankToNull(request.address()));
        vendor.setNotes(blankToNull(request.notes()));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static VendorResponse toResponse(Vendor v) {
        return new VendorResponse(v.getId(), v.getName(), v.getPhone(), v.getEmail(), v.getTinNumber(),
                v.getAddress(), v.getNotes(), v.getStatus());
    }
}
