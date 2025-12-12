package ru.romanov.chaos.api.config;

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

        coreV1.createNamespace(
                new V1Namespace()
                        .metadata(new V1ObjectMeta().name(namespace))
        ).execute();

        for (var entry : model.getServices().entrySet()) {
            String name = entry.getKey();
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

                appsV1.createNamespacedDeployment(namespace, deployment).execute();
        }

        return namespace;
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
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        e -> new Quantity(e.getValue())));
    }
}
