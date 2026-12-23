package za.co.kasiconnect.media;

public interface StorageService {

    void put(String key, byte[] content);

    byte[] get(String key);

    void delete(String key);
}
