package dev.kartografia.routing.bench;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Turns a {@link BenchmarkResult} into markdown tables, an SVG chart and JSON. Pure functions; nothing here touches the disk. */
public final class ReportWriter {

    private static final String[] COLORS = {"#3b6ea5", "#d98324", "#2f8f5b", "#8e5ea2", "#b8433f", "#5f6b7a"};
    private static final String DASH = "–";

    private ReportWriter() {
    }

    public static String markdown(BenchmarkResult r, Lang lang) {
        StringBuilder sb = new StringBuilder();
        sb.append("#### ").append(lang.profile).append(": ").append(r.profile()).append("\n\n");
        sb.append(lang.timeCaption).append("\n\n");
        table(sb, r, lang, cell -> String.format(Locale.ROOT, "%.2f / %.2f", cell.medianMs(), cell.p95Ms()));
        sb.append("\n").append(lang.settledCaption).append("\n\n");
        table(sb, r, lang, cell -> cell.medianSettled() < 0 ? DASH : String.format(Locale.ROOT, "%.0f", cell.medianSettled()));
        return sb.toString();
    }

    /** One table per comparison: the route another engine found against ours, per bucket. */
    public static String comparisonMarkdown(List<Comparison> comparisons, Lang lang) {
        StringBuilder sb = new StringBuilder();
        for (Comparison c : comparisons) {
            sb.append("#### ").append(lang.comparisonTitle).append(": ").append(c.profile()).append(", ").append(c.engine()).append("\n\n");
            sb.append(lang.comparisonCaption).append("\n\n").append(lang.comparisonHeader).append("\n|---|---|---|---|---|\n");
            for (BucketComparison b : c.buckets()) {
                sb.append("| ").append(b.bucket()).append(" | ").append(b.pairs()).append(" | ").append(b.notFound()).append(" | ");
                if (Double.isNaN(b.medianDistanceRatio())) {
                    sb.append(DASH).append(" | ").append(DASH);
                } else {
                    sb.append(String.format(Locale.ROOT, "%.2f (%.2f - %.2f) | %.2f", b.medianDistanceRatio(), b.p5DistanceRatio(),
                            b.p95DistanceRatio(), b.medianTimeRatio()));
                }
                sb.append(" |\n");
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    private interface CellFormat {
        String format(Cell cell);
    }

    private static void table(StringBuilder sb, BenchmarkResult r, Lang lang, CellFormat format) {
        sb.append("| ").append(lang.engine);
        for (Bucket b : r.buckets()) sb.append(" | ").append(b.name());
        sb.append(" |\n|---");
        for (int i = 0; i < r.buckets().size(); i++) sb.append("|---");
        sb.append("|\n");
        for (EngineResult e : r.engines()) {
            sb.append("| ").append(e.name());
            for (Cell c : e.cells()) sb.append(" | ").append(format.format(c));
            sb.append(" |\n");
        }
    }

    /** Grouped bars, one group per bucket, one bar per comparable engine; the value axis is logarithmic. */
    public static String svg(BenchmarkResult r) {
        List<EngineResult> engines = r.engines().stream().filter(EngineResult::comparable).toList();
        double min = Double.POSITIVE_INFINITY;
        double max = 0;
        for (EngineResult e : engines) {
            for (Cell c : e.cells()) {
                min = Math.min(min, Math.max(c.medianMs(), 1e-4));
                max = Math.max(max, Math.max(c.medianMs(), 1e-4));
            }
        }
        if (engines.isEmpty()) {
            min = 0.1;
            max = 1;
        }
        // Start the axis below the smallest value, so that a value sitting exactly on a power of ten still gets a visible bar.
        double lowDecade = Math.floor(Math.log10(min / 2));
        double highDecade = Math.max(Math.ceil(Math.log10(max)), lowDecade + 1);

        int width = 760;
        int height = 440;
        int left = 70;
        int top = 50;
        int plotH = 300;
        int plotW = width - left - 20;
        int baseline = top + plotH;
        int groupW = plotW / Math.max(r.buckets().size(), 1);
        int barW = Math.max(6, (groupW - 24) / Math.max(engines.size(), 1));

        StringBuilder sb = new StringBuilder();
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(width).append("\" height=\"").append(height)
                .append("\" viewBox=\"0 0 ").append(width).append(' ').append(height).append("\" font-family=\"sans-serif\" font-size=\"12\">\n");
        sb.append("<title>Median search time per engine and distance bucket, profile ").append(esc(r.profile())).append("</title>\n");
        sb.append("<rect x=\"0\" y=\"0\" width=\"").append(width).append("\" height=\"").append(height).append("\" fill=\"#ffffff\"/>\n");
        sb.append("<text x=\"").append(left).append("\" y=\"22\" font-size=\"14\" font-weight=\"bold\">Median search time (ms, log scale), profile: ")
                .append(esc(r.profile())).append("</text>\n");

        for (double d = lowDecade; d <= highDecade; d++) {
            double y = baseline - (d - lowDecade) / (highDecade - lowDecade) * plotH;
            sb.append(String.format(Locale.ROOT, "<line x1=\"%d\" y1=\"%.1f\" x2=\"%d\" y2=\"%.1f\" stroke=\"#dddddd\"/>\n", left, y, left + plotW, y));
            sb.append(String.format(Locale.ROOT, "<text x=\"%d\" y=\"%.1f\" text-anchor=\"end\">%s</text>\n", left - 6, y + 4, tick(d)));
        }

        for (int b = 0; b < r.buckets().size(); b++) {
            int groupX = left + b * groupW + 12;
            for (int e = 0; e < engines.size(); e++) {
                double value = Math.max(engines.get(e).cells().get(b).medianMs(), 1e-4);
                double h = Math.max(2.0, (Math.log10(value) - lowDecade) / (highDecade - lowDecade) * plotH);
                sb.append(String.format(Locale.ROOT,
                        "<rect class=\"bar\" data-engine=\"%s\" data-bucket=\"%s\" data-ms=\"%.4f\" x=\"%d\" y=\"%.1f\" width=\"%d\" height=\"%.1f\" fill=\"%s\"/>\n",
                        esc(engines.get(e).name()), esc(r.buckets().get(b).name()), value, groupX + e * barW, baseline - h, barW - 2, h,
                        COLORS[e % COLORS.length]));
            }
            sb.append(String.format(Locale.ROOT, "<text x=\"%d\" y=\"%d\" text-anchor=\"middle\">%s</text>\n",
                    groupX + engines.size() * barW / 2, baseline + 18, esc(r.buckets().get(b).name())));
        }

        for (int e = 0; e < engines.size(); e++) {
            int x = left + e * 150;
            sb.append(String.format(Locale.ROOT, "<rect x=\"%d\" y=\"%d\" width=\"12\" height=\"12\" fill=\"%s\"/>\n", x, baseline + 40, COLORS[e % COLORS.length]));
            sb.append(String.format(Locale.ROOT, "<text x=\"%d\" y=\"%d\">%s</text>\n", x + 18, baseline + 50, esc(engines.get(e).name())));
        }
        sb.append("</svg>\n");
        return sb.toString();
    }

    private static String tick(double decade) {
        double v = Math.pow(10, decade);
        return v >= 1 ? String.format(Locale.ROOT, "%.0f", v) : String.format(Locale.ROOT, "%s", trimmed(v));
    }

    private static String trimmed(double v) {
        String s = String.format(Locale.ROOT, "%.6f", v);
        return s.replaceAll("0+$", "");
    }

    public static String json(BenchmarkResult result, RunInfo info) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("seed", info.seed());
        root.put("pairsPerBucket", info.pairsPerBucket());
        root.put("environment", info.environment());
        root.put("result", result);
        try {
            return new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT).writeValueAsString(root);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The generated section of a README: all profiles, their charts, and the conditions of the run. */
    public static String readmeBlock(List<BenchmarkResult> results, RunInfo info, Lang lang) {
        return readmeBlock(results, List.of(), info, lang);
    }

    public static String readmeBlock(List<BenchmarkResult> results, List<Comparison> comparisons, RunInfo info, Lang lang) {
        StringBuilder sb = new StringBuilder();
        for (BenchmarkResult r : results) {
            sb.append(markdown(r, lang)).append("\n");
            sb.append("![").append(lang.chart).append(' ').append(r.profile()).append("](bench/results/").append(r.profile()).append("/chart.svg)\n\n");
        }
        sb.append(comparisonMarkdown(comparisons, lang));
        Environment env = info.environment();
        BenchmarkResult first = results.get(0);
        sb.append(lang.measuredOn).append(": ").append(env.cpu()).append(", ").append(env.cores()).append(" cores, ")
                .append(Math.round(env.ramMb() / 1024.0)).append(" GB RAM, ").append(env.os()).append(", ").append(env.jvm())
                .append(", max heap ").append(env.maxHeapMb()).append(" MB, ").append(env.capturedOn()).append(". seed ").append(info.seed())
                .append(", ").append(info.pairsPerBucket()).append(' ').append(lang.pairsPerBucket).append(", ")
                .append(first.warmupPasses()).append(' ').append(lang.warmup).append(", ").append(first.measuredPasses()).append(' ')
                .append(lang.measured).append(".\n\n");
        sb.append(lang.method).append(": [ADR-0006](docs/").append(lang.code).append("/adr/0006-benchmark.md).\n");
        return sb.toString();
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
