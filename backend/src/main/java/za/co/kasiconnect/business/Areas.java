package za.co.kasiconnect.business;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Optional;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Gauteng pilot areas with approximate centre points, for manual area selection. */
@Component
public class Areas {

    public record Area(String name, String city, double latitude, double longitude) {
    }

    private final List<Area> areas;

    public Areas(JsonMapper json) {
        try (var in = new ClassPathResource("areas.json").getInputStream()) {
            areas = List.copyOf(json.readValue(in, new TypeReference<List<Area>>() {
            }));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public List<Area> all() {
        return areas;
    }

    public Optional<Area> find(String name) {
        return areas.stream().filter(area -> area.name().equalsIgnoreCase(name)).findFirst();
    }
}
