package za.co.kasiconnect.identity.sms;

public interface SmsSender {

    /** Throws {@link SmsException} if the provider did not accept the message. */
    void send(String phone, String message);

    class SmsException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        public SmsException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
