package com.example.ecommerce.imports.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "import_jobs")
public class ImportJobEntity {
  @Id private UUID id;

  @Column(nullable = false, length = 20)
  private String status;

  @Column(name = "file_content", columnDefinition = "bytea")
  private byte[] fileContent;

  @Column(nullable = false, columnDefinition = "text")
  private String errors = "[]";

  @Column(name = "imported_count", nullable = false)
  private int importedCount;

  @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
  private Instant createdAt;

  protected ImportJobEntity() {}

  public static ImportJobEntity queued(UUID id, byte[] fileContent) {
    ImportJobEntity job = new ImportJobEntity();
    job.id = id;
    job.status = "QUEUED";
    job.fileContent = fileContent;
    return job;
  }

  public UUID id() {
    return id;
  }

  public String status() {
    return status;
  }

  public byte[] fileContent() {
    return fileContent;
  }

  public String errors() {
    return errors;
  }

  public int importedCount() {
    return importedCount;
  }

  public Instant createdAt() {
    return createdAt;
  }
}
