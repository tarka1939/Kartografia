package dev.kartografia.routing.bench;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

class ReportWriterTest {

    static final List<Bucket> BUCKETS = List.of(new Bucket("short", 1000, 3000), new Bucket("long", 8000, 15000));

    static BenchmarkResult sample() {
        EngineResult dijkstra = new EngineResult("dijkstra", true,
                List.of(new Cell(100, 1.5, 3.0, 1.7, 1000), new Cell(100, 40.0, 80.0, 45.0, 90000)));
        EngineResult astar = new EngineResult("astar", true,
                List.of(new Cell(100, 0.5, 1.0, 0.6, 250), new Cell(100, 10.0, 20.0, 11.0, 20000)));
        EngineResult snap = new EngineResult("snap", false,
                List.of(new Cell(100, 0.25, 0.5, 0.3, -1), new Cell(100, 0.25, 0.5, 0.3, -1)));
        return new BenchmarkResult("bike", 3, 5, BUCKETS, List.of(dijkstra, astar, snap));
    }

    static final Environment ENV = new Environment("Test OS 1", "Test CPU", 8, 16384, 4096, "Java 21", "2026-11-08");

    @Test
    void markdownHasHandCheckedRowsInEnglish() {
        String md = ReportWriter.markdown(sample(), Lang.EN);
        assertThat(md).contains("| Engine | short | long |");
        assertThat(md).contains("| dijkstra | 1.50 / 3.00 | 40.00 / 80.00 |");
        assertThat(md).contains("| astar | 0.50 / 1.00 | 10.00 / 20.00 |");
        assertThat(md).contains("| dijkstra | 1000 | 90000 |");
        assertThat(md).contains("| snap | 0.25 / 0.50 | 0.25 / 0.50 |");
        assertThat(md).contains("| snap | – | – |");
        assertThat(md).contains("bike");
    }

    @Test
    void markdownIsTranslatedToPolishButNumbersStayTheSame() {
        String md = ReportWriter.markdown(sample(), Lang.PL);
        assertThat(md).contains("| Silnik | short | long |");
        assertThat(md).contains("| dijkstra | 1.50 / 3.00 | 40.00 / 80.00 |");
        assertThat(md).doesNotContain("| Engine |");
    }

    @Test
    void svgIsWellFormedHasOneBarPerComparableEngineAndBucketAndBarsGrowWithTheValue() throws Exception {
        String svg = ReportWriter.svg(sample());
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
        NodeList all = doc.getElementsByTagName("rect");
        List<Element> bars = new ArrayList<>();
        for (int i = 0; i < all.getLength(); i++) {
            Element e = (Element) all.item(i);
            if ("bar".equals(e.getAttribute("class"))) bars.add(e);
        }
        assertThat(bars).hasSize(4); // dijkstra and astar x two buckets; "snap" is not comparable and not charted
        assertThat(bars).extracting(e -> e.getAttribute("data-engine")).doesNotContain("snap");
        assertThat(height(bars, "dijkstra", "short")).isGreaterThan(height(bars, "astar", "short"));
        assertThat(height(bars, "dijkstra", "long")).isGreaterThan(height(bars, "astar", "long"));
        assertThat(height(bars, "dijkstra", "long")).isGreaterThan(height(bars, "dijkstra", "short"));
    }

    static double height(List<Element> bars, String engine, String bucket) {
        return bars.stream()
                .filter(e -> engine.equals(e.getAttribute("data-engine")) && bucket.equals(e.getAttribute("data-bucket")))
                .mapToDouble(e -> Double.parseDouble(e.getAttribute("height")))
                .findFirst().orElseThrow();
    }

    @Test
    void jsonKeepsAllNumbersAndTheEnvironment() throws Exception {
        JsonNode json = new ObjectMapper().readTree(ReportWriter.json(sample(), new RunInfo(42, 100, ENV)));
        assertThat(json.get("seed").asLong()).isEqualTo(42);
        assertThat(json.get("pairsPerBucket").asInt()).isEqualTo(100);
        assertThat(json.get("environment").get("cpu").asText()).isEqualTo("Test CPU");
        assertThat(json.get("result").get("profile").asText()).isEqualTo("bike");
        assertThat(json.get("result").get("engines").get(0).get("cells").get(1).get("medianMs").asDouble()).isEqualTo(40.0);
    }

    @Test
    void injectorReplacesOnlyTheTextBetweenTheMarkers() {
        String readme = "# Title\nbefore\n" + ReadmeInjector.START + "\nold table\n" + ReadmeInjector.END + "\nafter\n";
        String result = ReadmeInjector.inject(readme, "new table");
        assertThat(result).isEqualTo("# Title\nbefore\n" + ReadmeInjector.START + "\nnew table\n" + ReadmeInjector.END + "\nafter\n");
    }

    @Test
    void injectingTwiceGivesTheSameText() {
        String readme = "a\n" + ReadmeInjector.START + "\nx\n" + ReadmeInjector.END + "\nb\n";
        String once = ReadmeInjector.inject(readme, "T");
        assertThat(ReadmeInjector.inject(once, "T")).isEqualTo(once);
    }

    @Test
    void missingOrMisorderedMarkersAreAnError() {
        assertThatThrownBy(() -> ReadmeInjector.inject("no markers", "T")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ReadmeInjector.inject(ReadmeInjector.END + "\n" + ReadmeInjector.START, "T"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void environmentCaptureFillsEveryField() {
        Environment e = Environment.capture();
        assertThat(e.os()).isNotBlank();
        assertThat(e.cpu()).isNotBlank();
        assertThat(e.jvm()).isNotBlank();
        assertThat(e.capturedOn()).matches("\\d{4}-\\d{2}-\\d{2}");
        assertThat(e.cores()).isGreaterThan(0);
        assertThat(e.maxHeapMb()).isGreaterThan(0);
        assertThat(e.ramMb()).isGreaterThan(0);
    }

    @Test
    void readmeBlockListsEveryProfileItsChartTheEnvironmentAndTheMethodLink() {
        BenchmarkResult foot = new BenchmarkResult("foot", 3, 5, BUCKETS, sample().engines());
        String en = ReportWriter.readmeBlock(List.of(sample(), foot), new RunInfo(42, 100, ENV), Lang.EN);
        assertThat(en).contains("bench/results/bike/chart.svg").contains("bench/results/foot/chart.svg");
        assertThat(en).contains("Test CPU").contains("seed 42").contains("docs/en/adr/0006-benchmark.md");
        String pl = ReportWriter.readmeBlock(List.of(sample()), new RunInfo(42, 100, ENV), Lang.PL);
        assertThat(pl).contains("docs/pl/adr/0006-benchmark.md").contains("Test CPU").contains("| Silnik |");
    }
}
