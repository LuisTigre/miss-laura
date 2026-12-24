package com.tigtech.misslaura.shared.infrastructure.storage;

import com.tigtech.misslaura.shared.storage.ImageStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class StorageConfig {

    @Bean
    ImageStore imageStore(@Value("${app.supabase.url}") String supabaseUrl,
                          @Value("${app.storage.secret-key:}") String secretKey,
                          @Value("${app.storage.bucket:business-images}") String bucket) {
        return new SupabaseImageStore(RestClient.builder(), supabaseUrl, secretKey, bucket);
    }
}
