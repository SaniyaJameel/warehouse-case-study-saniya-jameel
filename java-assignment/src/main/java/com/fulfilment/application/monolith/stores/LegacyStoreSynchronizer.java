package com.fulfilment.application.monolith.stores;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.TransactionPhase;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

/**
 * Propagates store changes to the legacy system. The observer runs in the AFTER_SUCCESS phase, so
 * the legacy system is only called once the change is committed to our database. If the
 * transaction rolls back, the event is discarded and the legacy system never hears about it.
 */
@ApplicationScoped
public class LegacyStoreSynchronizer {

  private static final Logger LOGGER = Logger.getLogger(LegacyStoreSynchronizer.class);

  @Inject LegacyStoreManagerGateway legacyStoreManagerGateway;

  void onStoreChanged(@Observes(during = TransactionPhase.AFTER_SUCCESS) StoreEvent event) {
    Store store = event.store();
    LOGGER.infof("Store %d committed, sending %s to legacy system", store.id, event.type());

    switch (event.type()) {
      case CREATED -> legacyStoreManagerGateway.createStoreOnLegacySystem(store);
      case UPDATED -> legacyStoreManagerGateway.updateStoreOnLegacySystem(store);
    }
  }
}
