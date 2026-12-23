package za.co.kasiconnect.media;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Removes files only once the database change that orphaned them has committed. */
@Component
public class StorageCleanup {

    public record FilesOrphaned(List<String> keys) {
    }

    private static final Logger log = LoggerFactory.getLogger(StorageCleanup.class);

    private final StorageService storage;

    public StorageCleanup(StorageService storage) {
        this.storage = storage;
    }

    @TransactionalEventListener
    void remove(FilesOrphaned event) {
        for (String key : event.keys()) {
            try {
                storage.delete(key);
            } catch (RuntimeException e) {
                log.error("Could not delete stored file {}", key, e);
            }
        }
    }
}
