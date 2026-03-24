package ru.romanov.chaos.target.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ru.romanov.chaos.target.util.constants.ValidationLimits;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api")
public class StressController {

    @GetMapping("/slow")
    public ResponseEntity<Map<String, Object>> slow(
            @RequestParam(defaultValue = "" + ValidationLimits.DEFAULT_SLOW_DELAY_MS) int delayMs
    ) throws InterruptedException {
        log.info("Slow endpoint called with delay={}ms", delayMs);
        Thread.sleep(delayMs);
        return ResponseEntity.ok(Map.of(
                "status", "ok",
                "delayMs", delayMs
        ));
    }

    @GetMapping("/stress")
    public ResponseEntity<Map<String, Object>> stress(
            @RequestParam(defaultValue = "" + ValidationLimits.DEFAULT_STRESS_ITERATIONS) int iterations
    ) {
        log.info("Stress endpoint called with iterations={}", iterations);
        long result = computePrimes(iterations);
        return ResponseEntity.ok(Map.of(
                "status", "ok",
                "iterations", iterations,
                "result", result
        ));
    }

    private long computePrimes(int limit) {
        long count = 0;
        for (int i = 2; i <= limit; i++) {
            if (isPrime(i)) {
                count++;
            }
        }
        return count;
    }

    private boolean isPrime(int n) {
        if (n < 2) return false;
        for (int i = 2; i * i <= n; i++) {
            if (n % i == 0) return false;
        }
        return true;
    }
}
