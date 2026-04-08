package ru.romanov.chaos.core.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/**
 * Параметры запуска хаос-эксперимента.
 * Передаются из API-слоя в chaos-core при создании эксперимента.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExperimentParams {

    /** ID деплоймента, над которым проводится эксперимент */
    private UUID deploymentId;

    /** Kubernetes namespace, в котором развёрнуто приложение */
    private String namespace;

    /** Имя конкретного пода (опционально — если null, выбирается случайный) */
    private String targetPod;

    /** Длительность эксперимента в секундах (для stress/network) */
    private int durationSeconds;

    /** Количество CPU ядер для stress-нагрузки (напр. "1", "0.5") */
    private String cpuLoad;

    /** Объём памяти для stress-нагрузки (напр. "256Mi") */
    private String memoryLoad;
    
}
