package za.co.kasiconnect.discovery;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import za.co.kasiconnect.common.error.ApiException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class NominatimLocationSearchTest {

    @Test
    void searchesWithAnIdentifyingUserAgentAndCachesResults() {
        RestClient.Builder builder = RestClient.builder();
        builder.baseUrl("https://nominatim.test")
                .defaultHeader("User-Agent",
                        "KasiConnect/0.1.0 (https://github.com/muzikology/kasi-connect)");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/search?")))
                .andExpect(requestTo(org.hamcrest.Matchers.containsString("q=Braamfontein")))
                .andExpect(header(HttpHeaders.USER_AGENT,
                        "KasiConnect/0.1.0 (https://github.com/muzikology/kasi-connect)"))
                .andRespond(withSuccess("""
                        [{"display_name":"Braamfontein, Johannesburg, South Africa",
                          "lat":"-26.193","lon":"28.034"}]
                        """, MediaType.APPLICATION_JSON));
        var search = new NominatimLocationSearch(builder.build(),
                Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));

        var first = search.search(" Braamfontein ");
        var cached = search.search("braamfontein");

        assertThat(first).containsExactly(new LocationSearch.Result(
                "Braamfontein, Johannesburg, South Africa", -26.193, 28.034));
        assertThat(cached).isEqualTo(first);
        server.verify();
    }

    @Test
    void rejectsShortSearchesWithoutCallingTheProvider() {
        var search = new NominatimLocationSearch(RestClient.builder()
                .baseUrl("https://nominatim.test")
                .build(),
                Clock.systemUTC());

        assertThatThrownBy(() -> search.search("ab"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("between 3 and 120");
    }
}
