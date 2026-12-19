package com.ecommerce.sportshub.events;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import java.util.List;

public interface OutboxRepository extends JpaRepository<OutboxEntry, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from OutboxEntry e where e.publishedAt is null order by e.createdAt, e.id")
    List<OutboxEntry> pending(Pageable page);
    long countByPublishedAtIsNull();
}
