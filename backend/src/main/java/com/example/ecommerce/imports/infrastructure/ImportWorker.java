package com.example.ecommerce.imports.infrastructure;

import jakarta.annotation.PreDestroy;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

@Component
public class ImportWorker {
  private final ThreadPoolExecutor executor =
      new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(10));

  public void execute(Runnable task) throws RejectedExecutionException {
    executor.execute(task);
  }

  @PreDestroy
  public void close() {
    executor.shutdown();
  }
}
