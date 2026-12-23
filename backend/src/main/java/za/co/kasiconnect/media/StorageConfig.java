package za.co.kasiconnect.media;

import java.net.URI;
import java.nio.file.Path;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

import za.co.kasiconnect.common.config.AppProperties;

@Configuration(proxyBeanMethods = false)
public class StorageConfig {

    @Bean
    StorageService storageService(AppProperties properties, Environment environment) {
        AppProperties.Storage storage = properties.storage();
        if ("s3".equals(storage.provider())) {
            var builder = S3Client.builder().region(Region.of(storage.region()));
            if (hasText(storage.endpoint())) {
                builder.endpointOverride(URI.create(storage.endpoint())).forcePathStyle(true);
            }
            if (hasText(storage.accessKey())) {
                builder.credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(storage.accessKey(), storage.secretKey())));
            }
            if (!hasText(storage.bucket())) {
                throw new IllegalStateException("STORAGE_BUCKET is required.");
            }
            return new S3StorageService(builder.build(), storage.bucket());
        }
        // A local directory is only durable enough for development unless chosen explicitly.
        if ("local".equals(storage.provider()) || environment.acceptsProfiles(Profiles.of("dev", "test"))) {
            return new LocalStorageService(Path.of(storage.localDir()));
        }
        throw new IllegalStateException("Set STORAGE_PROVIDER to s3, or to local with a persistent STORAGE_DIR.");
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
