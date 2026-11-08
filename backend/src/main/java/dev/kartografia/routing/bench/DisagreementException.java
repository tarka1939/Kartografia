package dev.kartografia.routing.bench;

/** Two engines returned different costs for the same pair; a speed comparison of a wrong answer is meaningless. */
public class DisagreementException extends RuntimeException {

    public DisagreementException(String message) {
        super(message);
    }
}
