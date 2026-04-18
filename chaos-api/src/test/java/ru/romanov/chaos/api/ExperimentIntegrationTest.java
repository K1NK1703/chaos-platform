package ru.romanov.chaos.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.romanov.chaos.api.config.KubernetesDeployer;
import ru.romanov.chaos.core.runner.ExperimentRunner;
import ru.romanov.chaos.db.entity.DeploymentRecord;
import ru.romanov.chaos.db.entity.ExperimentRecord;
import ru.romanov.chaos.db.enums.DeploymentStatus;
import ru.romanov.chaos.db.enums.ExperimentStatus;
import ru.romanov.chaos.db.enums.ExperimentType;
import ru.romanov.chaos.db.repository.DeploymentRepository;
import ru.romanov.chaos.db.repository.ExperimentRepository;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ExperimentIntegrationTest {

    private static final String BASE_URL = "/api/v1/chaos/experiments";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DeploymentRepository deploymentRepository;

    @Autowired
    private ExperimentRepository experimentRepository;

    @MockitoBean
    private KubernetesDeployer kubernetesDeployer;

    @MockitoBean
    private ExperimentRunner experimentRunner;

    private DeploymentRecord savedDeployment;

    @BeforeEach
    void setUp() {
        experimentRepository.deleteAll();
        deploymentRepository.deleteAll();

        LocalDateTime now = LocalDateTime.now();
        savedDeployment = deploymentRepository.save(new DeploymentRecord(
                null, "chaos-test-ns", DeploymentStatus.RUNNING, "services:", "/", null, null, now, now
        ));
    }

    private ExperimentRecord createExperimentRecord(ExperimentType type, ExperimentStatus status) {
        LocalDateTime now = LocalDateTime.now();
        ExperimentRecord record = new ExperimentRecord();
        record.setDeployment(savedDeployment);
        record.setType(type);
        record.setStatus(status);
        record.setCreatedAt(now);
        record.setUpdatedAt(now);
        return experimentRepository.save(record);
    }

    private String experimentRequestJson(UUID deploymentId, String type) {
        return """
                {
                    "deploymentId": "%s",
                    "type": "%s",
                    "durationSeconds": 30
                }
                """.formatted(deploymentId, type);
    }

    @Test
    @DisplayName("POST /experiments — submit POD_KILL returns 202")
    void submitExperiment_podKill_success() throws Exception {
        ExperimentRecord record = createExperimentRecord(
                ExperimentType.POD_KILL, ExperimentStatus.PENDING);

        when(experimentRunner.submit(eq(savedDeployment.getId()),
                eq(ExperimentType.POD_KILL), any()))
                .thenReturn(record.getId());

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(experimentRequestJson(savedDeployment.getId(), "POD_KILL")))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.experimentId", is(record.getId().toString())))
                .andExpect(jsonPath("$.deploymentId", is(savedDeployment.getId().toString())))
                .andExpect(jsonPath("$.type", is("POD_KILL")))
                .andExpect(jsonPath("$.status", is("PENDING")));
    }

    @Test
    @DisplayName("POST /experiments — missing deploymentId returns 400")
    void submitExperiment_missingDeploymentId() throws Exception {
        String body = """
                {
                    "type": "POD_KILL",
                    "durationSeconds": 30
                }
                """;

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /experiments — non-existing deployment returns 500")
    void submitExperiment_deploymentNotFound() throws Exception {
        UUID fakeId = UUID.randomUUID();

        when(experimentRunner.submit(eq(fakeId), any(), any()))
                .thenThrow(new IllegalArgumentException("Deployment not found: " + fakeId));

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(experimentRequestJson(fakeId, "POD_KILL")))
                .andExpect(status().isInternalServerError());
    }

    @Test
    @DisplayName("GET /experiments — returns list")
    void getAllExperiments_success() throws Exception {
        createExperimentRecord(ExperimentType.POD_KILL, ExperimentStatus.COMPLETED);
        createExperimentRecord(ExperimentType.RESOURCE_STRESS, ExperimentStatus.RUNNING);

        mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].type", notNullValue()));
    }

    @Test
    @DisplayName("GET /experiments?deploymentId=... — filter by deployment")
    void getExperimentsByDeployment_success() throws Exception {
        createExperimentRecord(ExperimentType.POD_KILL, ExperimentStatus.COMPLETED);

        mockMvc.perform(get(BASE_URL)
                        .param("deploymentId", savedDeployment.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].deploymentId", is(savedDeployment.getId().toString())));
    }

    @Test
    @DisplayName("GET /experiments/{id} — existing experiment returns 200")
    void getExperimentById_success() throws Exception {
        ExperimentRecord record = createExperimentRecord(
                ExperimentType.NETWORK_DELAY, ExperimentStatus.COMPLETED);

        mockMvc.perform(get(BASE_URL + "/{id}", record.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.experimentId", is(record.getId().toString())))
                .andExpect(jsonPath("$.type", is("NETWORK_DELAY")))
                .andExpect(jsonPath("$.status", is("COMPLETED")));
    }

    @Test
    @DisplayName("GET /experiments/{id} — non-existing returns 404")
    void getExperimentById_notFound() throws Exception {
        mockMvc.perform(get(BASE_URL + "/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode", is("NOT_FOUND")));
    }
}