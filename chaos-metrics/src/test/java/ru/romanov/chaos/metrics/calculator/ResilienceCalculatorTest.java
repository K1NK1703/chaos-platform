package ru.romanov.chaos.metrics.calculator;

import org.junit.jupiter.api.Test;
import ru.romanov.chaos.metrics.client.PrometheusSample;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ResilienceCalculatorTest {

    private final ResilienceCalculator calculator = new ResilienceCalculator();

    @Test
    void emptySeries_returnsZeros() {
        ResilienceMetrics metrics = calculator.calculate(List.of());

        assertThat(metrics.uptime()).isZero();
        assertThat(metrics.mttrSeconds()).isZero();
        assertThat(metrics.mtbfSeconds()).isZero();
    }

    @Test
    void allUp_uptime100AndZeroOutages() {
        List<PrometheusSample> series = makeSeries(5, new int[]{1, 1, 1, 1, 1});

        ResilienceMetrics metrics = calculator.calculate(series);

        assertThat(metrics.uptime()).isEqualTo(1.0);
        assertThat(metrics.mttrSeconds()).isZero();
        assertThat(metrics.mtbfSeconds()).isEqualTo(20.0); // window length, 0 outages → MTBF = window
    }

    @Test
    void singleOutage_mttrEqualsDowntime() {
        // [up, up, down, down, up, up, up] — шаг 5с, один сбой длительностью 10с (2 интервала по 5с)
        List<PrometheusSample> series = makeSeries(5, new int[]{1, 1, 0, 0, 1, 1, 1});

        ResilienceMetrics metrics = calculator.calculate(series);

        assertThat(metrics.uptime()).isEqualTo(5.0 / 7.0, within(1e-6));
        assertThat(metrics.mttrSeconds()).isEqualTo(10.0, within(1e-6));
        assertThat(metrics.mtbfSeconds()).isEqualTo(30.0, within(1e-6)); // window = 30s, 1 outage
    }

    @Test
    void twoOutages_mttrAverageMtbfDivided() {
        // шаг 5с, 9 точек, два сбоя: индексы 2 и 7
        List<PrometheusSample> series = makeSeries(5, new int[]{1, 1, 0, 1, 1, 1, 1, 0, 1});

        ResilienceMetrics metrics = calculator.calculate(series);

        assertThat(metrics.uptime()).isEqualTo(7.0 / 9.0, within(1e-6));
        // downtime: 5 + 5 = 10; outages = 2 → MTTR = 5
        assertThat(metrics.mttrSeconds()).isEqualTo(5.0, within(1e-6));
        // window = 40s, outages = 2 → MTBF = 20
        assertThat(metrics.mtbfSeconds()).isEqualTo(20.0, within(1e-6));
    }

    private List<PrometheusSample> makeSeries(int stepSeconds, int[] values) {
        double t0 = 1_000_000.0;
        return java.util.stream.IntStream.range(0, values.length)
                .mapToObj(i -> new PrometheusSample(t0 + i * stepSeconds, values[i]))
                .toList();
    }
}
