package ru.romanov.chaos.api.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import lombok.*;
import ru.romanov.chaos.api.config.EnvironmentDeserializer;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ComposeServiceModel {

    private String image;
    private String containerName;
    private List<String> ports;
    @JsonDeserialize(using = EnvironmentDeserializer.class)
    private List<String> environment;
    private Map<String, String> labels;
    private Deploy deploy;
    private List<String> dependsOn;
    private String restart;

}
