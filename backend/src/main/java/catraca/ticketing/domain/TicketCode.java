package catraca.ticketing.domain;

import java.security.SecureRandom;

/** What is typed at the check-in. Drawn securely, because a code that can be guessed lets someone else in. */
public record TicketCode(String value) {

    private static final int LENGTH = 8;
    /** Without 0, 1, I and O, easily mistaken for each other, and without Z, so that ZZZZZZZZ never exists. */
    private static final String ALPHABET = "23456789" + "ABCDEFGH" + "JKLMN" + "PQRSTUVWXY";
    private static final SecureRandom RANDOM = new SecureRandom();

    public static TicketCode draw() {
        StringBuilder code = new StringBuilder(LENGTH);
        while (code.length() < LENGTH) {
            code.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return new TicketCode(code.toString());
    }
}
