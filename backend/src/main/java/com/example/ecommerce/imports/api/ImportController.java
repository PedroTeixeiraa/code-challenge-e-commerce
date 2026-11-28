package com.example.ecommerce.imports.api;

import com.example.ecommerce.imports.application.ImportService;
import com.example.ecommerce.product.api.ApiMessage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/imports")
@Tag(name = "Imports", description = "Asynchronous create-only CSV product imports")
public class ImportController {
  private final ImportService imports;

  public ImportController(ImportService imports) {
    this.imports = imports;
  }

  @PostMapping(consumes = "multipart/form-data")
  @Operation(
      summary = "Submit a CSV import",
      description =
          "Accepts a CSV file up to 5 MB and returns a job to poll. The import is all-or-nothing and does not update existing products.")
  @ApiResponses({
    @ApiResponse(responseCode = "202", description = "Import job accepted"),
    @ApiResponse(
        responseCode = "400",
        description = "Empty or oversized file",
        content = @Content(schema = @Schema(implementation = ApiMessage.class)))
  })
  public ResponseEntity<ImportService.Job> submit(@RequestParam("file") MultipartFile file)
      throws IOException {
    if (file.isEmpty() || file.getSize() > 5_000_000) {
      throw new IllegalArgumentException("File must be between 1 byte and 5 MB");
    }
    return ResponseEntity.accepted().body(imports.submit(file.getBytes()));
  }

  @GetMapping("/{id}")
  @Operation(
      summary = "Get import status",
      description =
          "Returns the current state, validation errors, and imported product count for an import job.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Import job found"),
    @ApiResponse(
        responseCode = "404",
        description = "Import job not found",
        content = @Content(schema = @Schema(implementation = ApiMessage.class)))
  })
  public ImportService.Job get(@PathVariable UUID id) {
    return imports.get(id);
  }
}
