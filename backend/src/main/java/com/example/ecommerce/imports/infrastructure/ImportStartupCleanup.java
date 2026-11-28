package com.example.ecommerce.imports.infrastructure;

import com.example.ecommerce.imports.infrastructure.persistence.ImportJobPersistenceAdapter;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class ImportStartupCleanup {
  private final ImportJobPersistenceAdapter jobs;

  public ImportStartupCleanup(ImportJobPersistenceAdapter jobs) {
    this.jobs = jobs;
  }

  @EventListener(ApplicationReadyEvent.class)
  public void interruptUnfinishedJobs() {
    jobs.interruptUnfinished();
  }
}
