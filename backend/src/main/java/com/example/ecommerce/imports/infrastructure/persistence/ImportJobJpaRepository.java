package com.example.ecommerce.imports.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ImportJobJpaRepository extends JpaRepository<ImportJobEntity, UUID> {
  @Modifying
  @Query(
      """
      update ImportJobEntity job
      set job.status = 'INTERRUPTED',
          job.fileContent = null,
          job.errors = :errors
      where job.status in ('QUEUED', 'PROCESSING')
      """)
  int interruptUnfinished(@Param("errors") String errors);

  @Modifying
  @Query(
      "update ImportJobEntity job set job.status = 'PROCESSING' where job.id = :id and job.status = 'QUEUED'")
  int markProcessing(@Param("id") UUID id);

  @Modifying
  @Query(
      """
      update ImportJobEntity job
      set job.status = 'REJECTED', job.errors = :errors, job.fileContent = null
      where job.id = :id
      """)
  int reject(@Param("id") UUID id, @Param("errors") String errors);

  @Modifying
  @Query(
      """
      update ImportJobEntity job
      set job.status = 'SUCCEEDED', job.importedCount = :count, job.fileContent = null
      where job.id = :id
      """)
  int succeed(@Param("id") UUID id, @Param("count") int count);

  @Modifying
  @Query(
      """
      update ImportJobEntity job
      set job.status = 'FAILED', job.errors = :errors, job.fileContent = null
      where job.id = :id and job.status <> 'SUCCEEDED'
      """)
  int fail(@Param("id") UUID id, @Param("errors") String errors);
}
