package com.fulfilment.application.monolith.warehouses.domain.usecases;

import com.fulfilment.application.monolith.warehouses.domain.exceptions.WarehouseNotFoundException;
import com.fulfilment.application.monolith.warehouses.domain.exceptions.WarehouseValidationException;
import com.fulfilment.application.monolith.warehouses.domain.models.Warehouse;
import com.fulfilment.application.monolith.warehouses.domain.ports.ArchiveWarehouseOperation;
import com.fulfilment.application.monolith.warehouses.domain.ports.CreateWarehouseOperation;
import com.fulfilment.application.monolith.warehouses.domain.ports.ReplaceWarehouseOperation;
import com.fulfilment.application.monolith.warehouses.domain.ports.WarehouseStore;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.util.Objects;
import org.jboss.logging.Logger;

@ApplicationScoped
public class ReplaceWarehouseUseCase implements ReplaceWarehouseOperation {

  private static final Logger LOGGER = Logger.getLogger(ReplaceWarehouseUseCase.class);

  private final WarehouseStore warehouseStore;
  private final ArchiveWarehouseOperation archiveWarehouseOperation;
  private final CreateWarehouseOperation createWarehouseOperation;

  public ReplaceWarehouseUseCase(
      WarehouseStore warehouseStore,
      ArchiveWarehouseOperation archiveWarehouseOperation,
      CreateWarehouseOperation createWarehouseOperation) {
    this.warehouseStore = warehouseStore;
    this.archiveWarehouseOperation = archiveWarehouseOperation;
    this.createWarehouseOperation = createWarehouseOperation;
  }

  /**
   * A replacement is "archive the current warehouse, then create the new one with the same
   * business unit code". Both steps run in this single transaction: if the new warehouse fails any
   * creation rule, the archiving is rolled back and the current warehouse stays active.
   */
  @Override
  @Transactional
  public void replace(Warehouse newWarehouse) {
    Warehouse current = warehouseStore.findByBusinessUnitCode(newWarehouse.businessUnitCode);
    if (current == null) {
      throw new WarehouseNotFoundException(
          "No active warehouse with business unit code " + newWarehouse.businessUnitCode + ".");
    }

    if (newWarehouse.capacity == null || newWarehouse.capacity < current.stock) {
      throw new WarehouseValidationException(
          "New capacity cannot accommodate the current stock of " + current.stock + ".");
    }
    if (!Objects.equals(newWarehouse.stock, current.stock)) {
      throw new WarehouseValidationException(
          "New stock must match the current stock of " + current.stock + ".");
    }

    // Once the current warehouse is archived it no longer counts towards the business unit code
    // or the location limits, so the standard creation rules apply to the new one unchanged.
    archiveWarehouseOperation.archive(current);
    createWarehouseOperation.create(newWarehouse);

    LOGGER.infof(
        "Replaced warehouse %s: id %d archived, id %d is now active",
        newWarehouse.businessUnitCode, current.id, newWarehouse.id);
  }
}
