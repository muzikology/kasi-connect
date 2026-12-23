package za.co.kasiconnect.identity.sms;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Development only: writes messages to a local file instead of a phone, so codes never reach the logs. */
public class DevOutboxSmsSender implements SmsSender {

    private final Path outbox;

    public DevOutboxSmsSender(Path outbox) {
        this.outbox = outbox.toAbsolutePath();
    }

    @Override
    public synchronized void send(String phone, String message) {
        try {
            Files.createDirectories(outbox.getParent());
            Files.writeString(outbox, phone + "  " + message + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new SmsException("Could not write the development outbox.", e);
        }
    }
}
