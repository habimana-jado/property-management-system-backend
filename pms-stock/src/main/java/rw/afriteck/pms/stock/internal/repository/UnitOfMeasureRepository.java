package rw.afriteck.pms.stock.internal.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import rw.afriteck.pms.stock.internal.model.UnitOfMeasure;

import java.util.List;
import java.util.UUID;

public interface UnitOfMeasureRepository extends JpaRepository<UnitOfMeasure, UUID> {

    /** Is this code already a system unit? (system codes are unique among themselves) */
    boolean existsByCodeAndHotelIdIsNull(String code);

    /** Is this code already taken for the hotel: by a system unit or by one of its own? */
    @Query("select count(u) > 0 from UnitOfMeasure u where upper(u.code) = upper(:code) and (u.hotelId is null or u.hotelId = :hotelId)")
    boolean codeTakenFor(@Param("code") String code, @Param("hotelId") UUID hotelId);

    /** The system units and the hotel's own units, by group and code. */
    @Query("select u from UnitOfMeasure u where u.hotelId is null or u.hotelId = :hotelId order by u.unitGroup, u.code")
    List<UnitOfMeasure> findVisible(@Param("hotelId") UUID hotelId);

    /** System units only (what a platform operator, who has no hotel, works with). */
    @Query("select u from UnitOfMeasure u where u.hotelId is null order by u.unitGroup, u.code")
    List<UnitOfMeasure> findSystem();
}
