package ru.romanov.chaos.metrics.calculator;

import org.springframework.stereotype.Component;
import ru.romanov.chaos.metrics.client.PrometheusSample;

import java.util.List;

/**
 * Чистая функция: из временной серии probe_success (0/1) считает Uptime / MTTR / MTBF.
 *
 * Uptime    = доля точек со значением == 1.
 * Сбой      = переход 1 → 0 или серия, начинающаяся с 0.
 * Downtime  = сумма длительностей интервалов, где probe_success == 0.
 * MTTR      = totalDowntime / outageCount.
 * MTBF      = windowDuration / outageCount.
 */
@Component
public class ResilienceCalculator {

    public ResilienceMetrics calculate(List<PrometheusSample> series) {
        if (series == null || series.isEmpty()) {
            return new ResilienceMetrics(0.0, 0.0, 0.0);
        }

        int total = series.size();
        int upCount = 0;
        int outageCount = 0;
        double totalDowntime = 0.0;

        boolean prevUp = series.get(0).value() >= 0.5;
        if (!prevUp) {
            outageCount = 1;
        } else {
            upCount = 1;
        }

        for (int i = 1; i < total; i++) {
            PrometheusSample prev = series.get(i - 1);
            PrometheusSample curr = series.get(i);
            boolean currUp = curr.value() >= 0.5;

            if (currUp) {
                upCount++;
            } else {
                totalDowntime += curr.timestampSeconds() - prev.timestampSeconds();
                if (prevUp) {
                    outageCount++;
                }
            }
            prevUp = currUp;
        }

        double uptime = (double) upCount / total;
        double windowDuration = series.get(total - 1).timestampSeconds() - series.get(0).timestampSeconds();
        double mttr = outageCount > 0 ? totalDowntime / outageCount : 0.0;
        double mtbf = outageCount > 0 ? windowDuration / outageCount : windowDuration;

        return new ResilienceMetrics(uptime, mttr, mtbf);
    }
}
