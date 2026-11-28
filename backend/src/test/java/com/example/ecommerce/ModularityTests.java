package com.example.ecommerce;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

class ModularityTests {
  @Test
  void verifiesModuleBoundaries() {
    ApplicationModules.of(EcommerceApplication.class).verify();
  }
}
