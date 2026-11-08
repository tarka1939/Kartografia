package dev.kartografia.routing.importer;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/** Reads small OSM XML files (tests, hand-made data). Use {@link OsmPbfReader} for real extracts. */
public class OsmXmlReader implements OsmReader {

    @Override
    public OsmData read(Path file, BoundingBox bbox) throws IOException {
        XMLInputFactory factory = XMLInputFactory.newFactory();
        // Harden against XXE: no DTDs, no external entities.
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);

        Map<Long, Coord> nodes = new HashMap<>();
        List<OsmWay> ways = new ArrayList<>();
        try (InputStream in = Files.newInputStream(file)) {
            XMLStreamReader r = factory.createXMLStreamReader(in);
            long wayId = 0;
            List<Long> refs = null;
            Map<String, String> tags = null;
            while (r.hasNext()) {
                int event = r.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    switch (r.getLocalName()) {
                        case "node" -> {
                            double lat = Double.parseDouble(r.getAttributeValue(null, "lat"));
                            double lon = Double.parseDouble(r.getAttributeValue(null, "lon"));
                            if (bbox.contains(lat, lon)) {
                                nodes.put(Long.parseLong(r.getAttributeValue(null, "id")), new Coord(lat, lon));
                            }
                        }
                        case "way" -> {
                            wayId = Long.parseLong(r.getAttributeValue(null, "id"));
                            refs = new ArrayList<>();
                            tags = new HashMap<>();
                        }
                        case "nd" -> {
                            if (refs != null) refs.add(Long.parseLong(r.getAttributeValue(null, "ref")));
                        }
                        case "tag" -> {
                            if (tags != null) tags.put(r.getAttributeValue(null, "k"), r.getAttributeValue(null, "v"));
                        }
                        default -> { }
                    }
                } else if (event == XMLStreamConstants.END_ELEMENT && r.getLocalName().equals("way")) {
                    if (tags.containsKey("highway")) {
                        ways.add(new OsmWay(wayId, refs.stream().mapToLong(Long::longValue).toArray(), tags));
                    }
                    refs = null;
                    tags = null;
                }
            }
        } catch (XMLStreamException e) {
            throw new IOException("Cannot parse OSM XML " + file, e);
        }
        return new OsmData(nodes, ways);
    }
}
