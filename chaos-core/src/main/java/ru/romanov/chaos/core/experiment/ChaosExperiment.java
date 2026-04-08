package ru.romanov.chaos.core.experiment;

import ru.romanov.chaos.db.enums.ExperimentType;
import ru.romanov.chaos.core.model.ExperimentParams;
import ru.romanov.chaos.core.model.ExperimentResult;

/**
 * Контракт для всех хаос-экспериментов (Strategy pattern).
 *
 * Каждая реализация знает, как выполнить конкретный тип хаоса:
 * - PodKillExperiment — убивает под
 * - ResourceStressExperiment — нагружает CPU/память
 * - NetworkDelayExperiment — добавляет сетевые задержки (Неделя 4)
 *
 * ExperimentRunner выбирает нужную реализацию по ExperimentType.
 */
public interface ChaosExperiment {

    /** Какой тип эксперимента реализует этот класс */
    ExperimentType getType();

    /** Выполнить хаос-эксперимент с заданными параметрами */
    ExperimentResult execute(ExperimentParams params);
}
