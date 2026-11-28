package com.example.ecommerce;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.ecommerce.imports.api.ImportController;
import com.example.ecommerce.imports.application.ImportService;
import com.example.ecommerce.order.api.CheckoutController;
import com.example.ecommerce.order.application.CheckoutService;
import com.example.ecommerce.product.api.ProductController;
import com.example.ecommerce.product.application.ProductApplicationService;
import org.junit.jupiter.api.Test;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springdoc.core.properties.SwaggerUiOAuthProperties;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springdoc.webmvc.ui.SwaggerConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
    controllers = {ProductController.class, ImportController.class, CheckoutController.class})
@Import(OpenApiConfiguration.class)
@ImportAutoConfiguration({
  SpringDocConfiguration.class,
  SpringDocWebMvcConfiguration.class,
  SwaggerConfig.class
})
@EnableConfigurationProperties({
  SpringDocConfigProperties.class,
  SwaggerUiConfigProperties.class,
  SwaggerUiOAuthProperties.class
})
class ApiDocumentationIntegrationTest {
  @Autowired MockMvc mockMvc;

  @MockitoBean JdbcTemplate jdbc;

  @MockitoBean ProductApplicationService productService;

  @MockitoBean ImportService importService;

  @MockitoBean CheckoutService checkoutService;

  @Test
  void exposesDocumentedMarketplaceRoutes() throws Exception {
    mockMvc
        .perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.info.title").value("E-commerce Marketplace API"))
        .andExpect(jsonPath("$.servers[0].url").value("/"))
        .andExpect(jsonPath("$.paths['/api/products'].get").exists())
        .andExpect(jsonPath("$.paths['/api/products'].post").exists())
        .andExpect(jsonPath("$.paths['/api/products'].post.responses['201']").exists())
        .andExpect(
            jsonPath("$.paths['/api/products'].post.responses['201'].content['*/*'].schema.$ref")
                .value("#/components/schemas/Product"))
        .andExpect(
            jsonPath("$.paths['/api/products'].post.responses['400'].content['*/*'].schema.$ref")
                .value("#/components/schemas/ProductValidationError"))
        .andExpect(jsonPath("$.paths['/api/imports'].post").exists())
        .andExpect(
            jsonPath("$.paths['/api/imports'].post.responses['400'].content['*/*'].schema.$ref")
                .value("#/components/schemas/ApiMessage"))
        .andExpect(jsonPath("$.paths['/api/imports/{id}'].get").exists())
        .andExpect(jsonPath("$.paths['/api/orders'].post").exists())
        .andExpect(
            jsonPath("$.paths['/api/orders'].post.parameters[0].name").value("Idempotency-Key"))
        .andExpect(jsonPath("$.components.schemas.Order.properties.total.type").value("string"))
        .andExpect(jsonPath("$.components.schemas.Order.properties.total.example").value("25.00"))
        .andExpect(
            jsonPath("$.components.schemas.OrderItem.properties.unitPrice.type").value("string"))
        .andExpect(
            jsonPath(
                "$.components.schemas.ProductInput.required",
                containsInAnyOrder("name", "sku", "price", "stock")))
        .andExpect(jsonPath("$.components.schemas.CheckoutRequest.required").value("items"))
        .andExpect(jsonPath("$.components.schemas.Item.properties.quantity.minimum").value(1))
        .andExpect(
            jsonPath("$.paths['/api/products/{id}'].delete.responses['204'].content")
                .doesNotExist());
  }

  @Test
  void servesSwaggerUi() throws Exception {
    mockMvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
  }

  @Test
  void invalidProductReturnsFieldSpecificValidationErrors() throws Exception {
    mockMvc
        .perform(
            post("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"name":" ","sku":"","price":-1,"stock":-2}
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("Invalid product"))
        .andExpect(jsonPath("$.errors.name").value("Name is required"))
        .andExpect(jsonPath("$.errors.sku").value("SKU is required"))
        .andExpect(
            jsonPath("$.errors.price")
                .value("Price must be nonnegative with at most two decimal places"))
        .andExpect(jsonPath("$.errors.stock").value("Stock must be a nonnegative integer"));
  }

  @Test
  void oversizedImportReturnsMessageError() throws Exception {
    var file = new MockMultipartFile("file", "large.csv", "text/csv", new byte[5_000_001]);

    mockMvc
        .perform(multipart("/api/imports").file(file))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("File must be between 1 byte and 5 MB"));
  }
}
