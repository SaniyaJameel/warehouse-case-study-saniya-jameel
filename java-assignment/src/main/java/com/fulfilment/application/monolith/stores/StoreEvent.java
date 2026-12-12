package com.fulfilment.application.monolith.stores;

/** Fired inside the transaction that changes a {@link Store}; observed only after it commits. */
public record StoreEvent(Store store, Type type) {

  public enum Type {
    CREATED,
    UPDATED
  }
}
