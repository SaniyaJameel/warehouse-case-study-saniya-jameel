package com.fulfilment.application.monolith.warehouses.domain.usecases;

import com.fulfilment.application.monolith.warehouses.domain.models.Warehouse;
import com.fulfilment.application.monolith.warehouses.domain.ports.WarehouseStore;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Test double for the persistence port, so use cases are tested without a database. */
class InMemoryWarehouseStore implements WarehouseStore {

  final List<Warehouse> warehouses = new ArrayList<>();
  private long nextId = 1;

  /** Adds an active warehouse directly, bypassing the business rules. */
  Warehouse given(String businessUnitCode, String location, int capacity, int stock) {
    Warehouse warehouse = warehouse(businessUnitCode, location, capacity, stock);
    warehouse.createdAt = LocalDateTime.now();
    create(warehouse);
    return warehouse;
  }

  static Warehouse warehouse(String businessUnitCode, String location, Integer capacity, Integer stock) {
    Warehouse warehouse = new Warehouse();
    warehouse.businessUnitCode = businessUnitCode;
    warehouse.location = location;
    warehouse.capacity = capacity;
    warehouse.stock = stock;
    return warehouse;
  }

  @Override
  public List<Warehouse> getAll() {
    return warehouses.stream().filter(w -> w.archivedAt == null).toList();
  }

  @Override
  public void create(Warehouse warehouse) {
    warehouse.id = nextId++;
    warehouses.add(warehouse);
  }

  @Override
  public void update(Warehouse warehouse) {
    warehouses.replaceAll(w -> w.id.equals(warehouse.id) ? warehouse : w);
  }

  @Override
  public void remove(Warehouse warehouse) {
    warehouses.removeIf(w -> w.id.equals(warehouse.id));
  }

  @Override
  public Warehouse findByBusinessUnitCode(String buCode) {
    return getAll().stream().filter(w -> w.businessUnitCode.equals(buCode)).findFirst().orElse(null);
  }

  @Override
  public Warehouse findActiveById(Long id) {
    return getAll().stream().filter(w -> w.id.equals(id)).findFirst().orElse(null);
  }

  @Override
  public List<Warehouse> findByLocation(String location) {
    return getAll().stream().filter(w -> w.location.equals(location)).toList();
  }
}
