package test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards against floating image tags in the values and manifests used by CI tests.
 * A "latest" tag lets an upstream image release silently change what the tests run
 * (e.g. Bitbucket Mesh 5.0.0 requiring Java 25 broke the KinD Bitbucket test).
 */
class TestValuesImageTagTest {

    private static final Path TEST_CONFIG_DIR = Path.of("src/test/config");
    private static final ObjectMapper YAML = new ObjectMapper(new YAMLFactory());

    @Test
    void test_config_does_not_use_latest_image_tags() throws IOException {
        final List<String> violations = new ArrayList<>();

        try (Stream<Path> files = Files.walk(TEST_CONFIG_DIR)) {
            for (Path file : files.filter(TestValuesImageTagTest::isYaml).collect(Collectors.toList())) {
                try (var docs = YAML.readerFor(JsonNode.class).<JsonNode>readValues(file.toFile())) {
                    while (docs.hasNext()) {
                        findLatestImageTags(docs.next(), "", file, violations);
                    }
                }
            }
        }

        assertThat(violations)
                .describedAs("Test config must pin image tags instead of using 'latest'")
                .isEmpty();
    }

    private static boolean isYaml(Path path) {
        final String name = path.getFileName().toString();
        return Files.isRegularFile(path) && (name.endsWith(".yaml") || name.endsWith(".yml"));
    }

    private static void findLatestImageTags(JsonNode node, String path, Path file, List<String> violations) {
        if (node == null) {
            return;
        }
        if (node.isArray()) {
            for (int i = 0; i < node.size(); i++) {
                findLatestImageTags(node.get(i), path + "[" + i + "]", file, violations);
            }
            return;
        }
        if (!node.isObject()) {
            return;
        }
        for (var it = node.fields(); it.hasNext(); ) {
            final Map.Entry<String, JsonNode> field = it.next();
            final String fieldPath = path.isEmpty() ? field.getKey() : path + "." + field.getKey();
            final JsonNode value = field.getValue();

            if ("image".equals(field.getKey())) {
                // Helm values style: image: { tag: latest }
                if (value.isObject() && isLatest(value.path("tag").asText(null))) {
                    violations.add(file + ": " + fieldPath + ".tag is 'latest'");
                }
                // Kubernetes manifest style: image: repo:latest, or an untagged image (defaults to latest)
                if (value.isTextual() && isLatestImageRef(value.asText())) {
                    violations.add(file + ": " + fieldPath + " '" + value.asText() + "' uses the latest tag");
                }
            }
            findLatestImageTags(value, fieldPath, file, violations);
        }
    }

    private static boolean isLatest(String tag) {
        return tag != null && tag.trim().equalsIgnoreCase("latest");
    }

    private static boolean isLatestImageRef(String image) {
        final String ref = image.trim();
        if (ref.contains("@")) {
            return false; // pinned by digest
        }
        final String lastSegment = ref.substring(ref.lastIndexOf('/') + 1);
        final int colon = lastSegment.lastIndexOf(':');
        return colon < 0 || isLatest(lastSegment.substring(colon + 1));
    }
}
