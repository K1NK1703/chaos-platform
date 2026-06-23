package ru.romanov.chaos.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.romanov.chaos.api.config.KubernetesDeployer;
import ru.romanov.chaos.core.runner.ExperimentRunner;
import ru.romanov.chaos.db.entity.DeploymentRecord;
import ru.romanov.chaos.db.enums.DeploymentStatus;
import ru.romanov.chaos.db.repository.DeploymentRepository;
import ru.romanov.chaos.db.repository.ExperimentRepository;
import ru.romanov.chaos.api.util.ClockUtil;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DeploymentIntegrationTest {

    private static final String BASE_URL = "/api/v1/chaos/deployments";

    private static final String VALID_COMPOSE = """
            services:
              web:
                image: registry.local:5000/chaos-target-app:1.0
                ports:
                  - "8080:8080"
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DeploymentRepository deploymentRepository;

    @Autowired
    private ExperimentRepository experimentRepository;

    @MockitoBean
    private KubernetesDeployer kubernetesDeployer;

    @MockitoBean
    private ExperimentRunner experimentRunner;

    @BeforeEach
    void setUp() {
        experimentRepository.deleteAll();
        deploymentRepository.deleteAll();
    }

    @Test
    @DisplayName("POST /deployments — successful deploy returns 202")
    void deployCompose_success() throws Exception {
        when(kubernetesDeployer.deploy(any(), any(), any(), any(), any(), any())).thenReturn(null);

        MockMultipartFile file = new MockMultipartFile(
                "file", "docker-compose.yml",
                MediaType.TEXT_PLAIN_VALUE, VALID_COMPOSE.getBytes()
        );

        mockMvc.perform(multipart(BASE_URL).file(file))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.deploymentId", notNullValue()))
                .andExpect(jsonPath("$.namespaceName", notNullValue()))
                .andExpect(jsonPath("$.status", is("RUNNING")));
    }

    @Test
    @DisplayName("POST /deployments — empty file returns 400")
    void deployCompose_emptyFile() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "docker-compose.yml",
                MediaType.TEXT_PLAIN_VALUE, new byte[0]
        );

        mockMvc.perform(multipart(BASE_URL).file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode", is("VALIDATION_ERROR")));
    }

    @Test
    @DisplayName("POST /deployments — invalid file extension returns 400")
    void deployCompose_invalidExtension() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "docker-compose.txt",
                MediaType.TEXT_PLAIN_VALUE, VALID_COMPOSE.getBytes()
        );

        mockMvc.perform(multipart(BASE_URL).file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode", is("VALIDATION_ERROR")));
    }

    @Test
    @DisplayName("GET /deployments — returns list of deployments")
    void getAllDeployments_success() throws Exception {
        LocalDateTime now = ClockUtil.now();
        deploymentRepository.save(new DeploymentRecord(
                null, "chaos-ns-1", DeploymentStatus.RUNNING, VALID_COMPOSE, "/", null, null, now, now
        ));
        deploymentRepository.save(new DeploymentRecord(
                null, "chaos-ns-2", DeploymentStatus.RUNNING, VALID_COMPOSE, "/", null, null, now, now
        ));

        mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].namespaceName", notNullValue()))
                .andExpect(jsonPath("$[0].status", is("RUNNING")));
    }

    @Test
    @DisplayName("GET /deployments/{id} — existing deployment returns 200")
    void getDeploymentById_success() throws Exception {
        LocalDateTime now = ClockUtil.now();
        DeploymentRecord saved = deploymentRepository.save(new DeploymentRecord(
                null, "chaos-ns-get", DeploymentStatus.RUNNING, VALID_COMPOSE, "/", null, null, now, now
        ));

        mockMvc.perform(get(BASE_URL + "/{id}", saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deploymentId", is(saved.getId().toString())))
                .andExpect(jsonPath("$.namespaceName", is("chaos-ns-get")))
                .andExpect(jsonPath("$.status", is("RUNNING")));
    }

    @Test
    @DisplayName("GET /deployments/{id} — non-existing deployment returns 404")
    void getDeploymentById_notFound() throws Exception {
        UUID randomId = UUID.randomUUID();

        mockMvc.perform(get(BASE_URL + "/{id}", randomId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode", is("NOT_FOUND")));
    }

    @Test
    @DisplayName("DELETE /deployments/{id} — successful deletion returns 204")
    void deleteDeployment_success() throws Exception {
        doNothing().when(kubernetesDeployer).deleteNamespace(any());

        LocalDateTime now = ClockUtil.now();
        DeploymentRecord saved = deploymentRepository.save(new DeploymentRecord(
                null, "chaos-ns-del", DeploymentStatus.RUNNING, VALID_COMPOSE, "/", null, null, now, now
        ));

        mockMvc.perform(delete(BASE_URL + "/{id}", saved.getId()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(BASE_URL + "/{id}", saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("DELETED")));
    }

    @Test
    @DisplayName("DELETE /deployments/{id} — non-existing deployment returns 404")
    void deleteDeployment_notFound() throws Exception {
        UUID randomId = UUID.randomUUID();

        mockMvc.perform(delete(BASE_URL + "/{id}", randomId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode", is("NOT_FOUND")));
    }
}
