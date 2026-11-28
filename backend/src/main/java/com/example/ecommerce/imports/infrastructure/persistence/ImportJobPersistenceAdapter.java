package com.example.ecommerce.imports.infrastructure.persistence;

import com.example.ecommerce.imports.domain.ImportError;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class ImportJobPersistenceAdapter {
  private static final String INTERRUPTED_MESSAGE =
      "Processing was interrupted; upload the file again";

  private final ImportJobJpaRepository jobs;
  private final ObjectMapper objectMapper;

  public ImportJobPersistenceAdapter(ImportJobJpaRepository jobs, ObjectMapper objectMapper) {
    this.jobs = jobs;
    this.objectMapper = objectMapper;
  }

  @Transactional
  public void interruptUnfinished() {
    jobs.interruptUnfinished(
        encode(List.of(new ImportError(0, null, "file", INTERRUPTED_MESSAGE))));
  }

  @Transactional
  public void insert(UUID id, byte[] bytes) {
    jobs.saveAndFlush(ImportJobEntity.queued(id, bytes));
  }

  @Transactional(readOnly = true)
  public Optional<ImportJob> find(UUID id) {
    return jobs.findById(id)
        .map(job ->
            new ImportJob(job.id(), job.status(), decode(job.errors()), job.importedCount()));
  }

  @Transactional
  public void markProcessing(UUID id) {
    jobs.markProcessing(id);
  }

  @Transactional(readOnly = true)
  public byte[] loadFile(UUID id) {
    return jobs.findById(id)
        .map(ImportJobEntity::fileContent)
        .orElseThrow(() -> new IllegalArgumentException("Import file is unavailable"));
  }

  @Transactional
  public void reject(UUID id, List<ImportError> errors) {
    jobs.reject(id, encode(errors));
  }

  @Transactional
  public void succeed(UUID id, int count) {
    jobs.succeed(id, count);
  }

  @Transactional
  public void fail(UUID id, String message) {
    List<ImportError> errors = List.of(new ImportError(0, null, "file", message));
    jobs.fail(id, encode(errors));
  }

  private String encode(List<ImportError> errors) {
    try {
      return objectMapper.writeValueAsString(errors);
    } catch (JsonProcessingException error) {
      throw new IllegalStateException("Could not serialize import errors", error);
    }
  }

  private List<ImportError> decode(String errors) {
    try {
      return objectMapper.readValue(errors, new TypeReference<>() {});
    } catch (JsonProcessingException error) {
      throw new IllegalStateException("Could not deserialize import errors", error);
    }
  }

  public record ImportJob(UUID id, String status, List<ImportError> errors, int importedCount) {}
}
