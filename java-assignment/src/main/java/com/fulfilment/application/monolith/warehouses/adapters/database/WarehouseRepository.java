package com.fulfilment.application.monolith.warehouses.adapters.database;

import com.fulfilment.application.monolith.warehouses.domain.exceptions.WarehouseNotFoundException;
import com.fulfilment.application.monolith.warehouses.domain.models.Warehouse;
import com.fulfilment.application.monolith.warehouses.domain.ports.WarehouseStore;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class WarehouseRepository implements WarehouseStore, PanacheRepository<DbWarehouse> {

  @Override
  public List<Warehouse> getAll() {
    return toWarehouses(list("archivedAt is null"));
  }

  @Override
  public void create(Warehouse warehouse) {
    var entity = new DbWarehouse();
    entity.copyFrom(warehouse);
    persist(entity);
    warehouse.id = entity.id;
  }

  @Override
  public void update(Warehouse warehouse) {
    // the entity is managed, so the changes are written when the transaction commits
    requireEntity(warehouse).copyFrom(warehouse);
  }

  @Override
  public void remove(Warehouse warehouse) {
    delete(requireEntity(warehouse));
  }

  @Override
  public Warehouse findByBusinessUnitCode(String buCode) {
    return find("businessUnitCode = ?1 and archivedAt is null", buCode)
        .firstResultOptional()
        .map(DbWarehouse::toWarehouse)
        .orElse(null);
  }

  @Override
  public Warehouse findActiveById(Long id) {
    return find("id = ?1 and archivedAt is null", id)
        .firstResultOptional()
        .map(DbWarehouse::toWarehouse)
        .orElse(null);
  }

  @Override
  public List<Warehouse> findByLocation(String location) {
    return toWarehouses(list("location = ?1 and archivedAt is null", location));
  }

  private DbWarehouse requireEntity(Warehouse warehouse) {
    DbWarehouse entity = warehouse.id == null ? null : findById(warehouse.id);
    if (entity == null) {
      throw new WarehouseNotFoundException(
          "Warehouse with id " + warehouse.id + " does not exist.");
    }
    return entity;
  }

  private static List<Warehouse> toWarehouses(List<DbWarehouse> entities) {
    return entities.stream().map(DbWarehouse::toWarehouse).toList();
  }
}
