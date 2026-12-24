package com.tigtech.misslaura.shared.storage;

import java.util.UUID;

/** Public images of a business (logo, cover, service photos), kept outside the database. */
public interface ImageStore {

    /** Whether uploads work: false until the storage key is configured. */
    boolean configured();

    /** Stores the image under the business and returns its public address. */
    String store(UUID tenantId, String kind, String contentType, byte[] bytes);

    /** Whether {@code url} is an image this store keeps for that business. */
    boolean owns(UUID tenantId, String url);

    /** Removes an image of the business; does nothing for any other address. Never throws. */
    void delete(UUID tenantId, String url);
}
