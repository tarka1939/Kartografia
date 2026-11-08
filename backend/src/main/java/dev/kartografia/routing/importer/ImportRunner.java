package dev.kartografia.routing.importer;

import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Runs the import when started with {@code --import.file=<path>}, e.g.
 * {@code mvn -f backend spring-boot:run -Dspring-boot.run.arguments="--import.file=data/x.pbf --import.bbox=54.27,18.40,54.45,18.95 --spring.main.web-application-type=none"}.
 */
@Component
@ConditionalOnProperty("import.file")
public class ImportRunner implements CommandLineRunner {

    /** Roughly the city of Gdansk. */
    static final String DEFAULT_BBOX = "54.27,18.40,54.45,18.95";

    private static final Logger log = LoggerFactory.getLogger(ImportRunner.class);

    private final Neo4jGraphWriter writer;
    private final String file;
    private final String bbox;

    public ImportRunner(Neo4jGraphWriter writer,
                        @Value("${import.file}") String file,
                        @Value("${import.bbox:" + DEFAULT_BBOX + "}") String bbox) {
        this.writer = writer;
        this.file = file;
        this.bbox = bbox;
    }

    @Override
    public void run(String... args) throws Exception {
        Path path = Path.of(file);
        BoundingBox box = BoundingBox.parse(bbox);
        long t0 = System.currentTimeMillis();
        OsmData data = OsmReader.forFile(path).read(path, box);
        log.info("Read {} routable ways and {} nodes inside {} in {} ms", data.ways().size(), data.nodes().size(), box,
                System.currentTimeMillis() - t0);

        ImportedGraph graph = GraphBuilder.build(data);
        log.info("Built graph: {} junctions, {} segments", graph.junctions().size(), graph.segments().size());

        ImportReport report = writer.replaceGraph(graph);
        log.info("IMPORT REPORT: {} junctions, {} segments stored in Neo4j (total {} ms)", report.junctions(),
                report.segments(), System.currentTimeMillis() - t0);
    }
}
