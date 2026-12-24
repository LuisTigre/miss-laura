package com.tigtech.misslaura.shared.infrastructure.storage;

import com.tigtech.misslaura.shared.domain.ApplicationException;
import com.tigtech.misslaura.shared.storage.ImageFormat;
import com.tigtech.misslaura.shared.storage.ImageStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Images in a public Supabase Storage bucket, one folder per business. The secret key stays on the server; browsers only
 * ever see the public addresses. Without a key, uploads answer that they are not set up and everything else still works.
 */
public class SupabaseImageStore implements ImageStore {

    private static final Logger log = LoggerFactory.getLogger(SupabaseImageStore.class);

    private final RestClient client;
    private final String key;
    private final String bucket;
    private final String publicBase;
    private volatile boolean bucketReady;

    public SupabaseImageStore(RestClient.Builder builder, String supabaseUrl, String secretKey, String bucket) {
        String base = supabaseUrl.replaceAll("/+$", "");
        this.client = builder.baseUrl(base + "/storage/v1").build();
        this.key = secretKey == null ? "" : secretKey.trim();
        this.bucket = bucket;
        this.publicBase = base + "/storage/v1/object/public/" + bucket + "/";
    }

    @Override
    public boolean configured() {
        return !key.isEmpty();
    }

    @Override
    public String store(UUID tenantId, String kind, String contentType, byte[] bytes) {
        if (!configured()) {
            throw ApplicationException.unavailable("Image upload is not set up yet.");
        }
        ImageFormat format = ImageFormat.detect(bytes);
        String path = tenantId + "/" + kind + "-" + UUID.randomUUID() + "." + format.extension();
        try {
            ensureBucket();
            client.post().uri("/object/{bucket}/{path}", bucket, path)
                    .headers(auth())
                    .header("Cache-Control", "max-age=31536000")
                    .contentType(MediaType.parseMediaType(format.contentType()))
                    .body(bytes)
                    .retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            log.warn("Image upload failed: {}", e.getMessage());
            throw ApplicationException.unavailable("The image could not be saved. Try again in a moment.");
        }
        return publicBase + path;
    }

    @Override
    public boolean owns(UUID tenantId, String url) {
        return url != null && tenantId != null && url.startsWith(publicBase + tenantId + "/")
                && url.substring(publicBase.length()).matches("[0-9a-f-]{36}/[a-z]+-[0-9a-f-]{36}\\.(webp|png|jpg)");
    }

    @Override
    public void delete(UUID tenantId, String url) {
        if (!configured() || !owns(tenantId, url)) {
            return;
        }
        String path = url.substring(publicBase.length());
        try {
            client.delete().uri("/object/{bucket}/{path}", bucket, path).headers(auth()).retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            log.warn("Could not remove old image {}: {}", path, e.getMessage());
        }
    }

    private void ensureBucket() {
        if (bucketReady) {
            return;
        }
        try {
            client.post().uri("/bucket").headers(auth()).contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("id", bucket, "name", bucket, "public", true, "file_size_limit", ImageFormat.MAX_BYTES,
                            "allowed_mime_types", new String[]{"image/webp", "image/png", "image/jpeg"}))
                    .retrieve().toBodilessEntity();
        } catch (HttpClientErrorException e) {
            // Already there: Supabase answers 400 or 409 with "already exists".
            if (!(e.getStatusCode().value() == 409 || e.getResponseBodyAsString().contains("exists"))) {
                throw e;
            }
        }
        bucketReady = true;
    }

    /** New secret keys (sb_secret_...) go in the apikey header only; the old service_role JWT also as a bearer token. */
    private Consumer<HttpHeaders> auth() {
        return h -> {
            h.set("apikey", key);
            if (key.startsWith("eyJ")) {
                h.setBearerAuth(key);
            }
        };
    }
}
