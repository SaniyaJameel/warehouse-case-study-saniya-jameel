package com.fulfilment.application.monolith.warehouses.domain.usecases;

import static com.fulfilment.application.monolith.warehouses.domain.usecases.InMemoryWarehouseStore.warehouse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fulfilment.application.monolith.location.LocationGateway;
import com.fulfilment.application.monolith.warehouses.domain.exceptions.WarehouseValidationException;
import com.fulfilment.application.monolith.warehouses.domain.models.Warehouse;
import org.junit.jupiter.api.Test;

/**
 * Uses the real location catalogue: AMSTERDAM-001 allows 5 warehouses / total capacity 100,
 * TILBURG-001 allows 1 warehouse / total capacity 40.
 */
public class CreateWarehouseUseCaseTest {

  private final InMemoryWarehouseStore store = new InMemoryWarehouseStore();
  private final CreateWarehouseUseCase useCase =
      new CreateWarehouseUseCase(store, new LocationGateway());

  @Test
  public void createsValidWarehouse() {
    Warehouse warehouse = warehouse("MWH.100", "AMSTERDAM-001", 60, 20);

    useCase.create(warehouse);

    assertEquals(1, store.getAll().size());
    assertNotNull(warehouse.id);
    assertNotNull(warehouse.createdAt);
    assertNull(warehouse.archivedAt);
  }

  @Test
  public void acceptsCapacityThatExactlyFillsTheLocation() {
    store.given("MWH.001", "AMSTERDAM-001", 60, 10);

    useCase.create(warehouse("MWH.100", "AMSTERDAM-001", 40, 40));

    assertEquals(2, store.getAll().size());
  }

  @Test
  public void rejectsMissingBusinessUnitCode() {
    assertRejected(warehouse(" ", "AMSTERDAM-001", 60, 20), "required");
  }

  @Test
  public void rejectsMissingLocation() {
    assertRejected(warehouse("MWH.100", null, 60, 20), "required");
  }

  @Test
  public void rejectsMissingOrNonPositiveCapacity() {
    assertRejected(warehouse("MWH.100", "AMSTERDAM-001", null, 20), "Capacity");
    assertRejected(warehouse("MWH.100", "AMSTERDAM-001", 0, 0), "Capacity");
  }

  @Test
  public void rejectsMissingOrNegativeStock() {
    assertRejected(warehouse("MWH.100", "AMSTERDAM-001", 60, null), "Stock");
    assertRejected(warehouse("MWH.100", "AMSTERDAM-001", 60, -1), "Stock");
  }

  @Test
  public void rejectsStockAboveCapacity() {
    assertRejected(warehouse("MWH.100", "AMSTERDAM-001", 60, 61), "exceeds capacity");
  }

  @Test
  public void rejectsBusinessUnitCodeAlreadyInUse() {
    store.given("MWH.100", "AMSTERDAM-001", 10, 0);

    assertRejected(warehouse("MWH.100", "AMSTERDAM-002", 10, 0), "already exists");
  }

  @Test
  public void rejectsUnknownLocation() {
    assertRejected(warehouse("MWH.100", "NOWHERE-001", 60, 20), "not a valid location");
  }

  @Test
  public void rejectsWhenLocationHasMaximumNumberOfWarehouses() {
    store.given("MWH.001", "TILBURG-001", 10, 0);

    assertRejected(warehouse("MWH.100", "TILBURG-001", 10, 0), "maximum of 1");
  }

  @Test
  public void rejectsCapacityAboveWhatIsLeftInLocation() {
    store.given("MWH.001", "AMSTERDAM-001", 60, 10);

    assertRejected(warehouse("MWH.100", "AMSTERDAM-001", 41, 0), "does not fit");
  }

  @Test
  public void archivedWarehousesDoNotCountTowardsLimits() {
    Warehouse archived = store.given("MWH.100", "TILBURG-001", 40, 0);
    archived.archivedAt = archived.createdAt;

    useCase.create(warehouse("MWH.100", "TILBURG-001", 40, 0));

    assertEquals(1, store.getAll().size());
  }

  private void assertRejected(Warehouse warehouse, String expectedMessagePart) {
    int before = store.warehouses.size();

    var exception = assertThrows(WarehouseValidationException.class, () -> useCase.create(warehouse));

    assertTrue(
        exception.getMessage().contains(expectedMessagePart),
        "unexpected message: " + exception.getMessage());
    assertEquals(before, store.warehouses.size(), "nothing may be stored when validation fails");
  }
}
