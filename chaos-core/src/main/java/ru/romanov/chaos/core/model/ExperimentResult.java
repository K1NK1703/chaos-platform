package ru.romanov.chaos.core.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Результат выполнения хаос-эксперимента.
 * Возвращается из ChaosExperiment.execute() после завершения.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExperimentResult {

    /** Успешно ли завершился эксперимент */
    private boolean success;

    /** Человекочитаемое описание того, что произошло */
    private String message;

    /** Время начала эксперимента */
    private LocalDateTime startedAt;

    /** Время завершения эксперимента */
    private LocalDateTime finishedAt;
    
}
