package ru.romanov.chaos.core.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Component;
import ru.romanov.chaos.core.model.ExperimentParams;
import ru.romanov.chaos.core.runner.ExperimentRunner;
import ru.romanov.chaos.db.entity.ExperimentScheduleRecord;
import ru.romanov.chaos.db.repository.ExperimentScheduleRepository;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Планировщик хаос-экспериментов.
 *
 * Каждую минуту проверяет таблицу experiment_schedule:
 * - Берёт все enabled расписания
 * - Проверяет cron-выражение — пора ли запускать
 * - Если пора — делегирует в ExperimentRunner.submit()
 *
 * Cron-выражения в формате Spring (6 полей): "0 *\/5 * * * *" = каждые 5 минут.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ExperimentScheduler {

    private final ExperimentScheduleRepository scheduleRepository;
    private final ExperimentRunner experimentRunner;

    @Scheduled(fixedRate = 60_000)
    public void checkSchedules() {
        List<ExperimentScheduleRecord> schedules = scheduleRepository.findByEnabledTrue();

        if (schedules.isEmpty()) {
            return;
        }

        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);

        for (ExperimentScheduleRecord schedule : schedules) {
            if (shouldRunNow(schedule.getCronExpression(), now)) {
                log.info("Scheduled experiment triggered: schedule={}, type={}, deployment={}",
                        schedule.getId(), schedule.getType(), schedule.getDeployment().getId());

                ExperimentParams params = ExperimentParams.builder()
                        .targetPod(schedule.getTargetPod())
                        .durationSeconds(schedule.getDurationSeconds())
                        .cpuLoad(schedule.getCpuLoad())
                        .memoryLoad(schedule.getMemoryLoad())
                        .build();

                try {
                    experimentRunner.submit(
                            schedule.getDeployment().getId(),
                            schedule.getType(),
                            params);
                } catch (Exception e) {
                    log.error("Failed to submit scheduled experiment: schedule={}",
                            schedule.getId(), e);
                }
            }
        }
    }

    private boolean shouldRunNow(String cronExpression, LocalDateTime now) {
        try {
            CronExpression cron = CronExpression.parse(cronExpression);
            LocalDateTime next = cron.next(now.minusMinutes(1));
            return next != null && next.truncatedTo(ChronoUnit.MINUTES).equals(now);
        } catch (IllegalArgumentException e) {
            log.warn("Invalid cron expression: {}", cronExpression);
            return false;
        }
    }
}
