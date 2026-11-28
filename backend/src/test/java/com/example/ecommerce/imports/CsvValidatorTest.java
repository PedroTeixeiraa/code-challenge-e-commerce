package com.example.ecommerce.imports;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.ecommerce.imports.domain.CsvValidationResult;
import com.example.ecommerce.imports.domain.CsvValidator;
import com.example.ecommerce.imports.infrastructure.CsvValidationConfiguration;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class CsvValidatorTest {
  private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
  private static final AnnotationConfigApplicationContext CONTEXT = context();
  private final CsvValidator validator = CONTEXT.getBean(CsvValidator.class);

  private static AnnotationConfigApplicationContext context() {
    AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
    context.registerBean(jakarta.validation.Validator.class, FACTORY::getValidator);
    context.register(CsvValidationConfiguration.class);
    context.refresh();
    return context;
  }

  @AfterAll
  static void closeContext() {
    CONTEXT.close();
    FACTORY.close();
  }

  @Test
  void rejectsScriptMarkupInProductText() {
    var csv =
        "name,sku,description,category,price,stock,weight_kg\n"
            + "<script>alert('xss')</script>,SKU-1,'); DROP TABLE products; --,tools,9.99,1,\n";

    var result = validator.validate(csv.getBytes(StandardCharsets.UTF_8));

    assertTrue(result.products().isEmpty());
    assertTrue(result.errors().stream().anyMatch(error -> error.field().equals("name")));
  }

  @Test
  void detectsDuplicateSkuEvenWhenRecordsAreIdentical() {
    var csv =
        "name,sku,description,category,price,stock,weight_kg\n"
            + "Shoe,S-1,,,10.00,2,\n"
            + "Shoe,S-1,,,10.00,2,\n";

    var result = validator.validate(csv.getBytes(StandardCharsets.UTF_8));

    assertTrue(
        result.errors().stream()
            .anyMatch(
                error -> error.field().equals("sku") && error.message().contains("Duplicate")));
  }

  @Test
  void treatsTrimmedDuplicateSkusAsTheSameSku() {
    var csv =
        "name,sku,description,category,price,stock,weight_kg\n"
            + "Shoe, S-1 ,,,10.00,2,\n"
            + "Shoe,S-1,,,10.00,2,\n";

    var result = validator.validate(csv.getBytes(StandardCharsets.UTF_8));

    assertTrue(
        result.errors().stream()
            .anyMatch(
                error -> error.field().equals("sku") && error.message().contains("Duplicate")));
  }

  @Test
  void acceptsQuotedCommasAndSkipsEmptyRecords() {
    var csv =
        "name,sku,description,category,price,stock,weight_kg\n"
            + "\"Shoe, blue\",S-1,,,10.00,2,\n"
            + ",,,,,,\n";

    var result = validator.validate(csv.getBytes(StandardCharsets.UTF_8));

    assertTrue(result.errors().isEmpty());
    assertEquals(1, result.products().size());
    assertEquals("Shoe, blue", result.products().getFirst().name());
  }

  @Test
  void reportsInvalidPriceStockAndBlankNameInOnePass() {
    var csv =
        "name,sku,description,category,price,stock,weight_kg\n"
            + "Mat,M-1,,,free,-1,\n"
            + "   ,M-2,,,2.00,1,\n";

    var result = validator.validate(csv.getBytes(StandardCharsets.UTF_8));

    assertTrue(result.errors().stream().anyMatch(error -> error.field().equals("price")));
    assertTrue(result.errors().stream().anyMatch(error -> error.field().equals("stock")));
    assertTrue(result.errors().stream().anyMatch(error -> error.field().equals("name")));
  }

  @Test
  void rejectsMalformedQuotedCsv() {
    var csv = "name,sku,description,category,price,stock,weight_kg\n\"unfinished";

    var result = validator.validate(csv.getBytes(StandardCharsets.UTF_8));

    assertTrue(result.errors().stream().anyMatch(error -> error.field().equals("file")));
  }

  @Test
  void preservesSqlLookingTextAsData() {
    CsvValidationResult result =
        validate("O'Brien,SQL-1,'); DROP TABLE products; --,tools,1.00,1,\n");
    assertTrue(result.errors().isEmpty());
    assertEquals("'); DROP TABLE products; --", result.products().getFirst().description());
  }

  @Test
  void duplicateStateDoesNotLeakAcrossFiles() throws Exception {
    String csv = "Item,ONE,,,1.00,1,\n";
    assertTrue(validate(csv).errors().isEmpty());
    assertTrue(validate(csv).errors().isEmpty());
    try (java.util.concurrent.ExecutorService executor =
        java.util.concurrent.Executors.newFixedThreadPool(2)) {
      java.util.concurrent.Future<CsvValidationResult> first = executor.submit(() -> validate(csv));
      java.util.concurrent.Future<CsvValidationResult> second =
          executor.submit(() -> validate(csv));
      assertTrue(first.get(5, java.util.concurrent.TimeUnit.SECONDS).errors().isEmpty());
      assertTrue(second.get(5, java.util.concurrent.TimeUnit.SECONDS).errors().isEmpty());
    }
  }

  @Test
  void invalidRowsStillReserveTheirSkuInsideTheFile() {
    CsvValidationResult result = validate("Invalid,DUP,,,free,1,\nValid,DUP,,,1.00,1,\n");
    assertEquals(2, result.errors().size());
    assertEquals("Duplicate SKU; first appears on record 2", result.errors().get(1).message());
  }

  @Test
  void preservesPhysicalStartLinesAfterMultilineValues() {
    CsvValidationResult result =
        validate("Item,ONE,\"first\nsecond\",,1.00,1,\nBad,TWO,,,free,1,\n");
    assertEquals("first\nsecond", result.products().getFirst().description());
    assertEquals(4, result.errors().getFirst().line());
  }

  @Test
  void validatesHeaderAndRecordWidthBeforeFieldRules() {
    assertEquals(
        "file",
        validator.validate("wrong\n".getBytes(StandardCharsets.UTF_8)).errors().getFirst().field());
    CsvValidationResult result = validate("Missing,columns\n");
    assertEquals(1, result.errors().size());
    assertEquals("Expected seven fields", result.errors().getFirst().message());
  }

  @Test
  void rejectsMalformedUtf8() {
    assertEquals(
        "Malformed or unreadable CSV",
        validator.validate(new byte[] {(byte) 0xc3, 0x28}).errors().getFirst().message());
  }

  @Test
  void enforcesNumericSyntaxPrecisionAndStockRange() {
    CsvValidationResult result =
        validate(
            "Bad,N1,,,1e2,+1,1.00001\n"
                + "Bad,N2,,,100000000000000000.00,2147483648,1000000000000000.0000\n");
    assertEquals(6, result.errors().size());
    assertTrue(result.products().isEmpty());
    assertTrue(
        validate("Good,MAX,,,99999999999999999.99,2147483647,999999999999999.9999\n")
            .errors()
            .isEmpty());
  }

  @Test
  void countsOnlyNonemptyRecordsTowardLimit() {
    StringBuilder rows = new StringBuilder();
    for (int index = 0; index < 10000; index++) {
      rows.append("Item,S-").append(index).append(",,,1.00,1,\n,,,,,,\n");
    }
    assertEquals(10000, validate(rows.toString()).products().size());
    rows.append("Extra,EXTRA,,,1.00,1,\n");
    CsvValidationResult result = validate(rows.toString());
    assertEquals("Maximum 10000 nonempty records", result.errors().getFirst().message());
    assertEquals(10000, result.products().size());
  }

  @Test
  void rejectsEmptyAndHeaderOnlyFiles() {
    assertEquals(
        "CSV header is missing", validator.validate(new byte[0]).errors().getFirst().message());
    assertEquals("CSV contains no products", validate("").errors().getFirst().message());
  }

  private CsvValidationResult validate(String rows) {
    return validator.validate(
        ("name,sku,description,category,price,stock,weight_kg\n" + rows)
            .getBytes(StandardCharsets.UTF_8));
  }
}
