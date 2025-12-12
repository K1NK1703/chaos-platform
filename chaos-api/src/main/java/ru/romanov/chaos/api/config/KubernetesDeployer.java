package ru.romanov.chaos.api.config;

import io.kubernetes.client.custom.IntOrString;
import io.kubernetes.client.custom.Quantity;
import io.kubernetes.client.openapi.ApiException;
import io.kubernetes.client.openapi.apis.AppsV1Api;
import io.kubernetes.client.openapi.apis.CoreV1Api;
import io.kubernetes.client.openapi.models.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.romanov.chaos.api.model.ComposeModel;
import ru.romanov.chaos.api.model.ComposeServiceModel;
import ru.romanov.chaos.api.model.Deploy;
import ru.romanov.chaos.api.model.Resources;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class KubernetesDeployer {

    private final CoreV1Api coreV1;
    private final AppsV1Api appsV1;

    public String deploy(ComposeModel model) throws ApiException {

        String namespace = "chaos-" + UUID.randomUUID().toString().substring(0, 8);

        log.info("=== НАЧАЛО ДЕПЛОЯ ===");
        log.info("Создаю namespace: {}", namespace);

        log.info("Количество сервисов в compose: {}", model.getServices().size());
        if (model.getServices().isEmpty()) {
            log.warn("Список сервисов ПУСТ! Возвращаю только namespace");
            return namespace;
        }

        coreV1.createNamespace(
                new V1Namespace()
                        .metadata(new V1ObjectMeta().name(namespace))
        ).execute();
        log.info("Namespace создан: {}", namespace);

        for (var entry : model.getServices().entrySet()) {
            String name = entry.getKey();
            log.info("Обрабатываю сервис: {}", name);

            ComposeServiceModel service = entry.getValue();

            int replicas = Optional.ofNullable(service.getDeploy())
                    .map(Deploy::getReplicas)
                    .orElse(1);

            List<V1EnvVar> envVars = Optional.ofNullable(service.getEnvironment())
                    .orElse(List.of())
                    .stream()
                    .map(e -> {
                        String[] kv = e.split("=", 2);
                        return new V1EnvVar()
                                .name(kv[0])
                                .value(kv.length > 1 ? kv[1] : "");
                    })
                    .toList();

            V1ResourceRequirements resources = buildResources(service.getDeploy());

            V1Container container = new V1Container()
                    .name(service.getContainerName() != null ? service.getContainerName() : name)
                    .image(service.getImage())
                    .env(envVars)
                    .resources(resources);

            V1PodSpec podSpec = new V1PodSpec()
                    .containers(List.of(container));

            V1ObjectMeta podMeta = new V1ObjectMeta()
                    .labels(Map.of("app", name));

            V1PodTemplateSpec template = new V1PodTemplateSpec()
                    .metadata(podMeta)
                    .spec(podSpec);

            V1DeploymentSpec spec = new V1DeploymentSpec()
                    .replicas(replicas)
                    .selector(new V1LabelSelector().matchLabels(Map.of("app", name)))
                    .template(template);

            V1Deployment deployment = new V1Deployment()
                    .metadata(new V1ObjectMeta().name(name))
                    .spec(spec);

            log.info("Создаю deployment для сервиса: {}", name);
            try {
                appsV1.createNamespacedDeployment(namespace, deployment).execute();
                log.info("Deployment СОЗДАН для сервиса: {}", name);
            } catch (Exception e) {
                log.error("ОШИБКА создания deployment для {}: {}", name, e.getMessage(), e);
                throw e;
            }

            int port = Optional.ofNullable(service.getPorts())
                    .orElse(List.of())
                    .stream()
                    .findFirst()
                    .map(p -> p.split(":")[0])
                    .map(Integer::parseInt)
                    .orElse(80); // default

            createService(namespace, name, port);
        }

        log.info("=== ДЕПЛОЙ ЗАВЕРШЁН ===");
        return namespace;
    }

    private void createService(String namespace, String name, int port) throws ApiException {
        V1Service service = new V1Service()
                .metadata(new V1ObjectMeta().name(name))
                .spec(new V1ServiceSpec()
                        .selector(Map.of("app", name))
                        .ports(List.of(
                                new V1ServicePort()
                                        .port(port)
                                        .targetPort(new IntOrString(port))
                                        .protocol("TCP")
                        ))
                );

        log.info("Создаю service {} в namespace {}", name, namespace);

        coreV1.createNamespacedService(namespace, service).execute();
        log.info("Service {} создан", name);
    }

    private V1ResourceRequirements buildResources(Deploy deploy) {
        if (deploy == null || deploy.getResources() == null) return null;

        Resources r = deploy.getResources();

        Map<String, Quantity> limits = toQuantityMap(r.getLimits());
        Map<String, Quantity> requests = toQuantityMap(r.getReservations());

        if ((limits == null || limits.isEmpty()) && (requests == null || requests.isEmpty())) {
            return null;
        }
        return new V1ResourceRequirements()
                .limits(limits)
                .requests(requests);
    }

    private Map<String, Quantity> toQuantityMap(Map<String, String> in) {
        if (in == null || in.isEmpty()) return null;
        return in.entrySet()
                .stream()
                .filter(entry -> entry.getValue() != null)
                .map(entry -> {
                    String k8sResourceName = entry.getKey().equals("cpus") ? "cpu" : entry.getKey();
                    return Map.entry(k8sResourceName, new Quantity(entry.getValue()));
                })
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue
                ));
    }
}
