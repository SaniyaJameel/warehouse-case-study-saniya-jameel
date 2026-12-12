package com.fulfilment.application.monolith.warehouses.domain.exceptions;

/** Base type for business errors raised by the warehouse domain. */
public abstract class WarehouseException extends RuntimeException {

  protected WarehouseException(String message) {
    super(message);
  }
}
