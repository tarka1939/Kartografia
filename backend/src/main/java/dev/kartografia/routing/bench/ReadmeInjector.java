package dev.kartografia.routing.bench;

/** Replaces the generated part of a README, the text between two marker comments, and nothing else. */
public final class ReadmeInjector {

    public static final String START = "<!-- bench:start -->";
    public static final String END = "<!-- bench:end -->";

    private ReadmeInjector() {
    }

    public static String inject(String readme, String block) {
        int start = readme.indexOf(START);
        int end = start < 0 ? -1 : readme.indexOf(END, start + START.length());
        if (start < 0 || end < 0) {
            throw new IllegalArgumentException("README needs " + START + " followed by " + END);
        }
        return readme.substring(0, start + START.length()) + "\n" + block.stripTrailing() + "\n" + readme.substring(end);
    }
}
