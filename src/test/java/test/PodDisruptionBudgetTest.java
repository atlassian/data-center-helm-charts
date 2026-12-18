package test;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import test.helm.Helm;
import test.model.*;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static test.jackson.JsonNodeAssert.assertThat;

public class PodDisruptionBudgetTest {

    private Helm helm;

    @BeforeEach
    void initHelm(TestInfo testInfo) {
        helm = new Helm(testInfo);
    }

    @ParameterizedTest
    @EnumSource(value = Product.class, names = {"bamboo_agent"}, mode = EnumSource.Mode.EXCLUDE)
    void pod_disruption_budget_enabled_min_available(Product product) throws Exception {
        final var resources = helm.captureKubeResourcesFromHelmChart(product, Map.of(
                "podDisruptionBudget.enabled", "true",
                "podDisruptionBudget.minAvailable", "1"
        ));

        KubeResource pdb = resources.get(Kind.PodDisruptionBudget, product.getHelmReleaseName());
        assertThat(pdb.getSpec().get("minAvailable")).hasValueEqualTo(1);
    }

    @ParameterizedTest
    @EnumSource(value = Product.class, names = {"bamboo_agent"}, mode = EnumSource.Mode.EXCLUDE)
    void pod_disruption_budget_min_available_max_unavailable(Product product) throws Exception {
        final var resources = helm.captureKubeResourcesFromHelmChart(product, Map.of(
                "podDisruptionBudget.enabled", "true",
                "podDisruptionBudget.minAvailable", "1",
                "podDisruptionBudget.maxUnavailable", "2"
        ));

        // assert that when both mixAvailable and maxUnavailable are defined, only maxUnavailable is set in pdb
        KubeResource pdb = resources.get(Kind.PodDisruptionBudget, product.getHelmReleaseName());
        assertThat(pdb.getSpec().get("maxUnavailable")).hasValueEqualTo(2);
        assertThat(pdb.getSpec().path("minAvailable")).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = Product.class, names = {"bamboo_agent"}, mode = EnumSource.Mode.EXCLUDE)
    void pod_disruption_budget_annotations(Product product) throws Exception {
        final var resources = helm.captureKubeResourcesFromHelmChart(product, Map.of(
                "podDisruptionBudget.enabled", "true",
                "podDisruptionBudget.minAvailable", "1",
                "podDisruptionBudget.annotations.foo", "bar"
        ));

        KubeResource pdb = resources.get(Kind.PodDisruptionBudget, product.getHelmReleaseName());
        assertThat(pdb.getAnnotations().path("foo")).hasTextEqualTo("bar");
    }

    @ParameterizedTest
    @EnumSource(value = Product.class, names = {"bamboo_agent"}, mode = EnumSource.Mode.EXCLUDE)
    void pod_disruption_budget_labels(Product product) throws Exception {
        final var resources = helm.captureKubeResourcesFromHelmChart(product, Map.of(
                "podDisruptionBudget.enabled", "true",
                "podDisruptionBudget.minAvailable", "1",
                "podDisruptionBudget.labels.foo", "bar"
        ));

        KubeResource pdb = resources.get(Kind.PodDisruptionBudget, product.getHelmReleaseName());
        assertThat(pdb.getMetadata().path("labels").path("foo")).hasTextEqualTo("bar");
    }

    @ParameterizedTest
    @EnumSource(value = Product.class, names = {"bamboo_agent"}, mode = EnumSource.Mode.EXCLUDE)
    void pod_disruption_budget_max_unavailable_zero(Product product) throws Exception {
        final var resources = helm.captureKubeResourcesFromHelmChart(product, Map.of(
                "podDisruptionBudget.enabled", "true",
                "podDisruptionBudget.minAvailable", "1",
                "podDisruptionBudget.maxUnavailable", "0"
        ));

        KubeResource pdb = resources.get(Kind.PodDisruptionBudget, product.getHelmReleaseName());
        assertThat(pdb.getSpec().get("maxUnavailable")).hasValueEqualTo(0);
        assertThat(pdb.getSpec().path("minAvailable")).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = Product.class, names = "confluence")
    void synchrony_pod_disruption_budget_enabled_min_available(Product product) throws Exception {
        final var resources = helm.captureKubeResourcesFromHelmChart(product, Map.of(
                "synchrony.enabled", "true",
                "synchrony.podDisruptionBudget.enabled", "true",
                "synchrony.podDisruptionBudget.minAvailable", "1"
        ));

        final String synchronyName = product.getHelmReleaseName() + "-synchrony";
        KubeResource pdb = resources.get(Kind.PodDisruptionBudget, synchronyName);
        assertThat(pdb.getSpec().get("minAvailable")).hasValueEqualTo(1);
        assertThat(pdb.getSpec().path("selector").path("matchLabels"))
                .isEqualTo(resources.getStatefulSet(synchronyName).getSpec().path("selector").path("matchLabels"));
    }

    @ParameterizedTest
    @EnumSource(value = Product.class, names = "confluence")
    void synchrony_pod_disruption_budget_max_unavailable_takes_precedence(Product product) throws Exception {
        final var resources = helm.captureKubeResourcesFromHelmChart(product, Map.of(
                "synchrony.enabled", "true",
                "synchrony.podDisruptionBudget.enabled", "true",
                "synchrony.podDisruptionBudget.minAvailable", "1",
                "synchrony.podDisruptionBudget.maxUnavailable", "2"
        ));

        KubeResource pdb = resources.get(Kind.PodDisruptionBudget, product.getHelmReleaseName() + "-synchrony");
        assertThat(pdb.getSpec().get("maxUnavailable")).hasValueEqualTo(2);
        assertThat(pdb.getSpec().path("minAvailable")).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = Product.class, names = "confluence")
    void synchrony_pod_disruption_budget_max_unavailable_zero(Product product) throws Exception {
        final var resources = helm.captureKubeResourcesFromHelmChart(product, Map.of(
                "synchrony.enabled", "true",
                "synchrony.podDisruptionBudget.enabled", "true",
                "synchrony.podDisruptionBudget.minAvailable", "1",
                "synchrony.podDisruptionBudget.maxUnavailable", "0"
        ));

        KubeResource pdb = resources.get(Kind.PodDisruptionBudget, product.getHelmReleaseName() + "-synchrony");
        assertThat(pdb.getSpec().get("maxUnavailable")).hasValueEqualTo(0);
        assertThat(pdb.getSpec().path("minAvailable")).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = Product.class, names = "confluence")
    void synchrony_pod_disruption_budget_annotations_and_labels(Product product) throws Exception {
        final var resources = helm.captureKubeResourcesFromHelmChart(product, Map.of(
                "synchrony.enabled", "true",
                "synchrony.podDisruptionBudget.enabled", "true",
                "synchrony.podDisruptionBudget.minAvailable", "1",
                "synchrony.podDisruptionBudget.annotations.foo", "bar",
                "synchrony.podDisruptionBudget.labels.baz", "qux"
        ));

        KubeResource pdb = resources.get(Kind.PodDisruptionBudget, product.getHelmReleaseName() + "-synchrony");
        assertThat(pdb.getAnnotations().path("foo")).hasTextEqualTo("bar");
        assertThat(pdb.getMetadata().path("labels").path("baz")).hasTextEqualTo("qux");
    }

    @ParameterizedTest
    @EnumSource(value = Product.class, names = "confluence")
    void synchrony_pod_disruption_budget_not_created_when_synchrony_disabled(Product product) throws Exception {
        final var resources = helm.captureKubeResourcesFromHelmChart(product, Map.of(
                "synchrony.enabled", "false",
                "synchrony.podDisruptionBudget.enabled", "true",
                "synchrony.podDisruptionBudget.minAvailable", "1"
        ));

        assertTrue(resources.getAll(Kind.PodDisruptionBudget).isEmpty());
    }
}
