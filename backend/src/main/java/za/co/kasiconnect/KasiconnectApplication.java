package za.co.kasiconnect;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

// Excluded so no default user with a logged password is created before Phase 2.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class KasiconnectApplication {

    public static void main(String[] args) {
        SpringApplication.run(KasiconnectApplication.class, args);
    }
}
