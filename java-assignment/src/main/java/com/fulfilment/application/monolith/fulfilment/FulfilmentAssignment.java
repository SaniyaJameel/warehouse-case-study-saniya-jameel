package com.fulfilment.application.monolith.fulfilment;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * States that a Warehouse fulfils a Product for a Store. The warehouse is referenced by its
 * business unit code, so the assignment carries over to the new warehouse when one is replaced.
 */
@Entity
@Table(
    name = "fulfilment_assignment",
    uniqueConstraints =
        @UniqueConstraint(columnNames = {"storeId", "productId", "warehouseBusinessUnitCode"}))
public class FulfilmentAssignment extends PanacheEntity {

  public Long storeId;

  public Long productId;

  public String warehouseBusinessUnitCode;
}
