package com.fulfilment.application.monolith.warehouses.domain.ports;

import com.fulfilment.application.monolith.warehouses.domain.models.Warehouse;
import java.util.List;

/**
 * Persistence port for warehouses. Archived warehouses are kept only as history, so every query
 * here returns active (non-archived) warehouses only.
 */
public interface WarehouseStore {

  List<Warehouse> getAll();

  /** Persists the warehouse and sets its generated {@code id}. */
  void create(Warehouse warehouse);

  void update(Warehouse warehouse);

  void remove(Warehouse warehouse);

  /** Returns the active warehouse with this business unit code, or {@code null}. */
  Warehouse findByBusinessUnitCode(String buCode);

  /** Returns the active warehouse with this id, or {@code null}. */
  Warehouse findActiveById(Long id);

  List<Warehouse> findByLocation(String location);
}
