package dev.kartografia.routing.bench;

/** Words used in generated reports; the numbers are identical in both languages (decimal point, as in the frontend). */
public enum Lang {
    EN("en", "Engine", "Search time per query in ms, median / 95th percentile over pairs.",
            "Nodes settled per query (median over pairs); a dash means the engine does not report it.",
            "Profile", "Method and caveats", "Measured on", "pairs per bucket", "warm-up passes", "measured passes", "chart",
            "Route compared with ours", "Ratios are the other engine's value divided by ours, over the pairs it found a route for; "
            + "the engines use different cost models, so a ratio of 1 is not expected.",
            "| Bucket | Pairs | No route | Distance ratio: median (p5 - p95) | Time ratio: median |"),
    PL("pl", "Silnik", "Czas wyszukiwania jednego zapytania w ms, mediana / 95. percentyl po parach.",
            "Odwiedzone węzły na zapytanie (mediana po parach); kreska oznacza, że silnik tego nie podaje.",
            "Profil", "Metoda i zastrzeżenia", "Zmierzono na", "par na przedział", "przebiegów rozgrzewki", "przebiegów pomiarowych", "wykres",
            "Trasa w porównaniu z naszą", "Stosunki to wartość drugiego silnika podzielona przez naszą, po parach, dla których znalazł trasę; "
            + "silniki mają różne modele kosztu, więc stosunku 1 się nie spodziewamy.",
            "| Przedział | Pary | Brak trasy | Stosunek dystansu: mediana (p5 - p95) | Stosunek czasu: mediana |");

    final String code;
    final String engine;
    final String timeCaption;
    final String settledCaption;
    final String profile;
    final String method;
    final String measuredOn;
    final String pairsPerBucket;
    final String warmup;
    final String measured;
    final String chart;
    final String comparisonTitle;
    final String comparisonCaption;
    final String comparisonHeader;

    Lang(String code, String engine, String timeCaption, String settledCaption, String profile, String method, String measuredOn,
         String pairsPerBucket, String warmup, String measured, String chart, String comparisonTitle, String comparisonCaption,
         String comparisonHeader) {
        this.code = code;
        this.engine = engine;
        this.timeCaption = timeCaption;
        this.settledCaption = settledCaption;
        this.profile = profile;
        this.method = method;
        this.measuredOn = measuredOn;
        this.pairsPerBucket = pairsPerBucket;
        this.warmup = warmup;
        this.measured = measured;
        this.chart = chart;
        this.comparisonTitle = comparisonTitle;
        this.comparisonCaption = comparisonCaption;
        this.comparisonHeader = comparisonHeader;
    }
}
