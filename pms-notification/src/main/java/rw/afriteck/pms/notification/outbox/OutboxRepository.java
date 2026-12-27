package rw.afriteck.pms.notification.outbox;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OutboxRepository extends JpaRepository<OutboxMessage, UUID> {

    /** Messages due now, locked for this run; rows another instance has already locked are skipped. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("select m from OutboxMessage m where m.status = rw.afriteck.pms.notification.outbox.OutboxStatus.PENDING and m.nextAttemptAt <= :now order by m.nextAttemptAt")
    List<OutboxMessage> claimDue(@Param("now") Instant now, Pageable limit);

    /** Messages left in SENDING since before {@code cutoff}: the server stopped while sending them. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("select m from OutboxMessage m where m.status = rw.afriteck.pms.notification.outbox.OutboxStatus.SENDING and m.updatedAt < :cutoff")
    List<OutboxMessage> findStuck(@Param("cutoff") Instant cutoff);

    @Query("select count(m) from OutboxMessage m where m.sentAt >= :since or m.status = rw.afriteck.pms.notification.outbox.OutboxStatus.SENDING")
    long countSentOrSendingSince(@Param("since") Instant since);

    List<OutboxMessage> findTop50ByOrderByCreatedAtDesc();

    List<OutboxMessage> findTop50ByStatusOrderByCreatedAtDesc(OutboxStatus status);

    @Modifying
    @Query("delete from OutboxMessage m where m.status in (rw.afriteck.pms.notification.outbox.OutboxStatus.SENT, rw.afriteck.pms.notification.outbox.OutboxStatus.FAILED) and m.updatedAt < :before")
    int deleteFinishedBefore(@Param("before") Instant before);
}
