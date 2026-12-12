package com.fulfilment.application.monolith.warehouses.domain.usecases;

import com.fulfilment.application.monolith.warehouses.domain.exceptions.WarehouseValidationException;
import com.fulfilment.application.monolith.warehouses.domain.models.Location;
import com.fulfilment.application.monolith.warehouses.domain.models.Warehouse;
import com.fulfilment.application.monolith.warehouses.domain.ports.CreateWarehouseOperation;
import com.fulfilment.application.monolith.warehouses.domain.ports.LocationResolver;
import com.fulfilment.application.monolith.warehouses.domain.ports.WarehouseStore;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import org.jboss.logging.Logger;

@ApplicationScoped
public class CreateWarehouseUseCase implements CreateWarehouseOperation {

  private static final Logger LOGGER = Logger.getLogger(CreateWarehouseUseCase.class);

  private final WarehouseStore warehouseStore;
  private final LocationResolver locationResolver;

  public CreateWarehouseUseCase(WarehouseStore warehouseStore, LocationResolver locationResolver) {
    this.warehouseStore = warehouseStore;
    this.locationResolver = locationResolver;
  }

  @Override
  @Transactional
  public void create(Warehouse warehouse) {
    validateFields(warehouse);
    validateBusinessUnitCodeIsFree(warehouse);
    validateFitsInLocation(warehouse);

    warehouse.createdAt = LocalDateTime.now();
    warehouse.archivedAt = null;
    warehouseStore.create(warehouse);

    LOGGER.infof(
        "Created warehouse %s at %s (capacity %d, stock %d)",
        warehouse.businessUnitCode, warehouse.location, warehouse.capacity, warehouse.stock);
  }

  private void validateFields(Warehouse warehouse) {
    if (isBlank(warehouse.businessUnitCode) || isBlank(warehouse.location)) {
      throw new WarehouseValidationException("Business unit code and location are required.");
    }
    if (warehouse.capacity == null || warehouse.capacity <= 0) {
      throw new WarehouseValidationException("Capacity must be greater than zero.");
    }
    if (warehouse.stock == null || warehouse.stock < 0) {
      throw new WarehouseValidationException("Stock must be zero or greater.");
    }
    if (warehouse.stock > warehouse.capacity) {
      throw new WarehouseValidationException(
          "Stock (" + warehouse.stock + ") exceeds capacity (" + warehouse.capacity + ").");
    }
  }

  private void validateBusinessUnitCodeIsFree(Warehouse warehouse) {
    if (warehouseStore.findByBusinessUnitCode(warehouse.businessUnitCode) != null) {
      throw new WarehouseValidationException(
          "Business unit code " + warehouse.businessUnitCode + " already exists.");
    }
  }

  private void validateFitsInLocation(Warehouse warehouse) {
    Location location = locationResolver.resolveByIdentifier(warehouse.location);
    if (location == null) {
      throw new WarehouseValidationException(
          "Location " + warehouse.location + " is not a valid location.");
    }

    List<Warehouse> warehousesAtLocation = warehouseStore.findByLocation(warehouse.location);
    if (warehousesAtLocation.size() >= location.maxNumberOfWarehouses) {
      throw new WarehouseValidationException(
          "Location "
              + warehouse.location
              + " already has its maximum of "
              + location.maxNumberOfWarehouses
              + " warehouse(s).");
    }

    // the location limit applies to the sum of the capacities of all its warehouses
    int capacityInUse = warehousesAtLocation.stream().mapToInt(w -> w.capacity).sum();
    if (capacityInUse + warehouse.capacity > location.maxCapacity) {
      throw new WarehouseValidationException(
          "Capacity "
              + warehouse.capacity
              + " does not fit in location "
              + warehouse.location
              + ": "
              + capacityInUse
              + " of "
              + location.maxCapacity
              + " is already in use.");
    }
  }

  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }
}
