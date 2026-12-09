package com.samwan.mysfa.notifications.application;

/** Hands a message to the mail server. Implemented in infrastructure (SMTP). */
public interface EmailSender {

    Result send(String to, String subject, String body);

    /**
     * @param accepted  the server took the message
     * @param permanent a failure that retrying cannot fix (e.g. the mailbox does not exist)
     * @param code      the server's reply code, when known (legacy {@code response_code})
     * @param text      the reply or error (legacy {@code response_text})
     */
    record Result(boolean accepted, boolean permanent, String code, String text) {

        public static Result accepted(String code, String text) {
            return new Result(true, false, code, text);
        }

        public static Result failed(boolean permanent, String code, String text) {
            return new Result(false, permanent, code, text);
        }
    }
}
