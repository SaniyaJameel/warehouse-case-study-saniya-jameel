package com.fulfilment.application.monolith.warehouses.domain.exceptions;

/** The request breaks a business rule (duplicate code, unknown location, capacity, stock...). */
public class WarehouseValidationException extends WarehouseException {

  public WarehouseValidationException(String message) {
    super(message);
  }
}
