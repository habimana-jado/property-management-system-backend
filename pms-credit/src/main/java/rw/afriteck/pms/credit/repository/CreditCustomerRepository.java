package rw.afriteck.pms.credit.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import rw.afriteck.pms.credit.entity.CreditCustomer;

import java.util.Optional;
import java.util.UUID;

public interface CreditCustomerRepository extends JpaRepository<CreditCustomer, UUID> {

    Page<CreditCustomer> findAllByOrderByFullNameAsc(Pageable pageable);

    /** {@code name} is a lower-cased LIKE pattern, {@code phone} a LIKE pattern on the normalized number. */
    @Query("""
        SELECT c FROM CreditCustomer c
        WHERE lower(c.fullName) LIKE :name OR c.phoneNumber LIKE :phone
        ORDER BY c.fullName
        """)
    Page<CreditCustomer> search(@Param("name") String name, @Param("phone") String phone, Pageable pageable);

    Optional<CreditCustomer> findByPhoneNumber(String phoneNumber);

    boolean existsByPhoneNumber(String phoneNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CreditCustomer c WHERE c.id = :id")
    Optional<CreditCustomer> findByIdForUpdate(@Param("id") UUID id);
}
