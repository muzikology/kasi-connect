package za.co.kasiconnect.discovery;

import java.util.List;

public interface LocationSearch {

    record Result(String displayName, double latitude, double longitude) {
    }

    List<Result> search(String query);
}
