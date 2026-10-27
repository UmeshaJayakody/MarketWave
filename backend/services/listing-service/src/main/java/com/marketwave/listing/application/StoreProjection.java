package com.marketwave.listing.application;

import com.marketwave.listing.application.port.StoreDirectory;
import com.marketwave.listing.application.port.StoreDirectory.StoreRef;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Applies site-service events to the local store directory, inside the consumer's transaction. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class StoreProjection {

    private final StoreDirectory stores;

    public StoreProjection(StoreDirectory stores) {
        this.stores = stores;
    }

    public void storeCreated(UUID storeId, String handle, String name, UUID ownerId, String city) {
        stores.saveStore(new StoreRef(storeId, handle, name, null, city));
        stores.saveMember(storeId, ownerId, "OWNER");
    }

    public void storeUpdated(UUID storeId, String handle, String name, String logoUrl, String city) {
        stores.saveStore(new StoreRef(storeId, handle, name, logoUrl, city));
    }
}
