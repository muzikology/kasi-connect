package za.co.kasiconnect.discovery;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LocationSearchController {

    public record Request(@NotBlank @Size(min = 3, max = 120) String query) {
    }

    private final LocationSearch locations;

    public LocationSearchController(LocationSearch locations) {
        this.locations = locations;
    }

    @PostMapping("/geocoding/search")
    List<LocationSearch.Result> search(@Valid @RequestBody Request request) {
        return locations.search(request.query());
    }
}
