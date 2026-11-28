package com.example.ecommerce.imports.application;

import com.example.ecommerce.imports.domain.CsvValidationResult;
import com.example.ecommerce.imports.domain.CsvValidator;
import com.example.ecommerce.imports.domain.ImportError;
import com.example.ecommerce.imports.infrastructure.ImportWorker;
import com.example.ecommerce.imports.infrastructure.persistence.ImportJobPersistenceAdapter;
import com.example.ecommerce.product.api.ProductCatalog;
import com.example.ecommerce.product.api.ProductCatalog.ImportedProduct;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ImportService {
  public record Job(UUID id, String status, List<ImportError> errors, int importedCount) {}

  private final TransactionTemplate transaction;
  private final ProductCatalog products;
  private final ImportJobPersistenceAdapter jobs;
  private final ImportWorker worker;
  private final CsvValidator validator;
  private final ExistingSkuValidator existingSkus;

  public ImportService(
      TransactionTemplate transaction,
      ProductCatalog products,
      ImportJobPersistenceAdapter jobs,
      ImportWorker worker,
      CsvValidator validator,
      ExistingSkuValidator existingSkus) {
    this.transaction = transaction;
    this.products = products;
    this.jobs = jobs;
    this.worker = worker;
    this.validator = validator;
    this.existingSkus = existingSkus;
  }

  public Job submit(byte[] bytes) {
    if (bytes.length == 0 || bytes.length > 5_000_000) {
      throw new IllegalArgumentException("File must be between 1 byte and 5 MB");
    }
    UUID id = UUID.randomUUID();
    jobs.insert(id, bytes);
    try {
      worker.execute(() -> process(id));
    } catch (RejectedExecutionException ex) {
      fail(id, "The import queue is full; please try again");
    }
    return get(id);
  }

  public Job get(UUID id) {
    ImportJobPersistenceAdapter.ImportJob job =
        jobs.find(id).orElseThrow(() -> new NoSuchElementException("Import not found"));
    return new Job(job.id(), job.status(), job.errors(), job.importedCount());
  }

  private void process(UUID id) {
    try {
      jobs.markProcessing(id);
      byte[] bytes = jobs.loadFile(id);
      CsvValidationResult result = validator.validate(bytes);
      List<ImportError> errors = new ArrayList<>(result.errors());
      errors.addAll(existingSkus.validate(result.products()));
      errors.sort(Comparator.comparingLong(ImportError::line));
      if (!errors.isEmpty()) {
        jobs.reject(id, errors);
        return;
      }
      transaction.executeWithoutResult(status -> {
        products.createImportedBatch(
            result.products().stream()
                .map(row ->
                    new ImportedProduct(
                        row.name(),
                        row.sku(),
                        row.description(),
                        row.category(),
                        row.price(),
                        row.stock(),
                        row.weight()))
                .toList());
        jobs.succeed(id, result.products().size());
      });
    } catch (DataAccessException ex) {
      fail(
          id,
          "Import failed due to a database conflict or unavailable database; no products were imported. Try again.");
    } catch (Exception ex) {
      fail(id, "Import failed; no products were imported. Upload the file again.");
    }
  }

  private void fail(UUID id, String message) {
    jobs.fail(id, message);
  }
}
