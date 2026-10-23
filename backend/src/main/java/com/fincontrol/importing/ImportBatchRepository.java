package com.fincontrol.importing;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ImportBatchRepository extends JpaRepository<ImportBatch, UUID> {

  Optional<ImportBatch> findByIdAndUserId(UUID id, UUID userId);

  List<ImportBatch> findByUserIdAndStatusNotOrderByCreatedAtDesc(
      UUID userId, ImportStatus status, Pageable pageable);

  @Modifying
  @Query("delete from ImportBatch b where b.status = :status and b.createdAt < :before")
  int deleteByStatusAndCreatedAtBefore(ImportStatus status, Instant before);
}
