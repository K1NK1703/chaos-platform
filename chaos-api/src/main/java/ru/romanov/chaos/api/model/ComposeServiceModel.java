package ru.romanov.chaos.api.model;

import lombok.*;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
public class ComposeServiceModel {

    private String image;

    private String containerName;

    private List<String> ports;

    private List<String> environment;

    private Map<String, String> labels;

    private Deploy deploy;

    private List<String> dependsOn;

    private String restart;

}
