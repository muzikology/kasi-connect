package za.co.kasiconnect.media;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import za.co.kasiconnect.common.config.AppProperties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class S3StorageTest {

    @Container
    static final GenericContainer<?> S3 = new GenericContainer<>(DockerImageName.parse("adobe/s3mock:5.2.3"))
            .withEnv("COM_ADOBE_TESTING_S3MOCK_STORE_INITIAL_BUCKETS", "photos")
            .withExposedPorts(9090)
            .waitingFor(Wait.forListeningPort());

    private static AppProperties properties(String provider, String endpoint) {
        return new AppProperties(null, null, null, null, new AppProperties.Storage(provider, "target/storage-test",
                "photos", "af-south-1", endpoint, "test", "test"), null);
    }

    @Test
    void storesReadsAndDeletesThroughAnS3CompatibleEndpoint() {
        StorageService storage = new StorageConfig().storageService(
                properties("s3", "http://" + S3.getHost() + ":" + S3.getMappedPort(9090)), new MockEnvironment());
        byte[] photo = { 1, 2, 3 };

        storage.put("businesses/a/b.jpg", photo);
        assertThat(storage.get("businesses/a/b.jpg")).isEqualTo(photo);

        storage.delete("businesses/a/b.jpg");
        assertThatThrownBy(() -> storage.get("businesses/a/b.jpg")).hasMessageContaining("key does not exist");
    }

    @Test
    void productionNeedsAnExplicitProvider() {
        var production = new MockEnvironment();
        production.setActiveProfiles("prod");

        assertThatThrownBy(() -> new StorageConfig().storageService(properties("", null), production))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void localStorageCannotEscapeItsDirectory() {
        StorageService storage = new StorageConfig().storageService(properties("local", null), new MockEnvironment());

        assertThatThrownBy(() -> storage.put("../outside.jpg", new byte[1]))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
