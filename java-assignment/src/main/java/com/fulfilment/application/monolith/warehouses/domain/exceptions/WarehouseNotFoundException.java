package com.fulfilment.application.monolith.warehouses.domain.exceptions;

/** No active warehouse matches the given identifier. */
public class WarehouseNotFoundException extends WarehouseException {

  public WarehouseNotFoundException(String message) {
    super(message);
  }
}
