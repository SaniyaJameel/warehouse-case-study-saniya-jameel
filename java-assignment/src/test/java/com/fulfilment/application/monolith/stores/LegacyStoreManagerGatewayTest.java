package com.fulfilment.application.monolith.stores;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import org.junit.jupiter.api.Test;

public class LegacyStoreManagerGatewayTest {

  private final LegacyStoreManagerGateway gateway = new LegacyStoreManagerGateway();

  @Test
  public void writesStoreToLegacySystem() {
    Store store = new Store("LEGACY-STORE");
    store.quantityProductsInStock = 3;

    assertDoesNotThrow(() -> gateway.createStoreOnLegacySystem(store));
    assertDoesNotThrow(() -> gateway.updateStoreOnLegacySystem(store));
  }

  @Test
  public void failureInLegacySystemDoesNotPropagate() {
    // a path separator in the name makes the temp-file creation fail inside the gateway
    assertDoesNotThrow(() -> gateway.createStoreOnLegacySystem(new Store("no/such/dir")));
  }
}
