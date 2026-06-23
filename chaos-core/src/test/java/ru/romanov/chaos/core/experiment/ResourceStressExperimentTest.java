package ru.romanov.chaos.core.experiment;

import org.junit.jupiter.api.Test;
import ru.romanov.chaos.core.model.ExperimentParams;

import static org.assertj.core.api.Assertions.assertThat;

class ResourceStressExperimentTest {

    private final ResourceStressExperiment experiment =
            new ResourceStressExperiment(null, null);

    @Test
    void buildsCpuAndMemoryStressCommand() {
        ExperimentParams params = ExperimentParams.builder()
                .durationSeconds(60)
                .cpuLoad("1")
                .memoryLoad("128M")
                .build();

        String json = experiment.buildStressCommandJson(params);

        assertThat(json).isEqualTo(
                "[\"stress\",\"--cpu\",\"1\",\"--vm\",\"1\",\"--vm-bytes\",\"128M\",\"--timeout\",\"60s\"]");
    }

    @Test
    void omitsCpuWhenNotRequested() {
        ExperimentParams params = ExperimentParams.builder()
                .durationSeconds(30)
                .memoryLoad("256M")
                .build();

        String json = experiment.buildStressCommandJson(params);

        assertThat(json).isEqualTo(
                "[\"stress\",\"--vm\",\"1\",\"--vm-bytes\",\"256M\",\"--timeout\",\"30s\"]");
    }
}
