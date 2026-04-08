package ru.romanov.chaos.core.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * Конфигурация асинхронного выполнения экспериментов.
 *
 * Эксперименты запускаются в отдельном пуле потоков, чтобы:
 * - API-запрос возвращался сразу (202 Accepted)
 * - Долгие эксперименты (stress на 60с) не блокировали сервер
 * - Можно было запускать несколько экспериментов параллельно
 */
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncConfig {

    @Bean(name = "experimentExecutor")
    public Executor experimentExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(25);
        executor.setThreadNamePrefix("chaos-exp-");
        executor.initialize();
        return executor;
    }
}
