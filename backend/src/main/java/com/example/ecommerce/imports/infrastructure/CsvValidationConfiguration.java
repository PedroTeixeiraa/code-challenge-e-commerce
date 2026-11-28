package com.example.ecommerce.imports.infrastructure;

import com.example.ecommerce.imports.domain.CsvInput;
import com.example.ecommerce.imports.domain.CsvRowMapper;
import com.example.ecommerce.imports.domain.CsvValidator;
import com.example.ecommerce.imports.domain.validation.CategoryValidator;
import com.example.ecommerce.imports.domain.validation.ColumnCountValidator;
import com.example.ecommerce.imports.domain.validation.CsvRowRule;
import com.example.ecommerce.imports.domain.validation.DecimalParser;
import com.example.ecommerce.imports.domain.validation.DuplicateSkuValidator;
import com.example.ecommerce.imports.domain.validation.HeaderValidator;
import com.example.ecommerce.imports.domain.validation.NameValidator;
import com.example.ecommerce.imports.domain.validation.PlainTextRule;
import com.example.ecommerce.imports.domain.validation.PriceValidator;
import com.example.ecommerce.imports.domain.validation.RecordLimitValidator;
import com.example.ecommerce.imports.domain.validation.SkuValidator;
import com.example.ecommerce.imports.domain.validation.StockParser;
import com.example.ecommerce.imports.domain.validation.StockValidator;
import com.example.ecommerce.imports.domain.validation.WeightValidator;
import jakarta.validation.Validator;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;

@Configuration(proxyBeanMethods = false)
public class CsvValidationConfiguration {
  @Bean
  public CsvInput csvInput() {
    return new CsvReader();
  }

  @Bean
  public DecimalParser decimalParser() {
    return new DecimalParser();
  }

  @Bean
  public StockParser stockParser() {
    return new StockParser();
  }

  @Bean
  public CsvValidator csvValidator(
      CsvInput input, List<CsvRowRule> rules, DecimalParser decimals, StockParser stock) {
    return new CsvValidator(
        input,
        new HeaderValidator(),
        new ColumnCountValidator(),
        new RecordLimitValidator(),
        rules,
        new CsvRowMapper(decimals, stock));
  }

  @Bean
  @Order(10)
  public NameValidator nameValidator(Validator validator) {
    return new NameValidator(validator);
  }

  @Bean
  @Order(20)
  public SkuValidator skuValidator(Validator validator) {
    return new SkuValidator(validator);
  }

  @Bean
  @Order(30)
  public DuplicateSkuValidator duplicateSkuValidator() {
    return new DuplicateSkuValidator();
  }

  @Bean
  @Order(40)
  public CategoryValidator categoryValidator(Validator validator) {
    return new CategoryValidator(validator);
  }

  @Bean
  @Order(50)
  public PriceValidator priceValidator(DecimalParser parser) {
    return new PriceValidator(parser);
  }

  @Bean
  @Order(60)
  public WeightValidator weightValidator(DecimalParser parser) {
    return new WeightValidator(parser);
  }

  @Bean
  @Order(70)
  public StockValidator stockValidator(StockParser parser) {
    return new StockValidator(parser);
  }

  @Bean
  @Order(80)
  public PlainTextRule plainTextRule() {
    return new PlainTextRule();
  }
}
