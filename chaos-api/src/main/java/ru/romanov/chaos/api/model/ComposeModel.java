package ru.romanov.chaos.api.model;

import lombok.*;

import java.util.Map;

@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
public class ComposeModel {

    private String version;

    private Map<String, ComposeServiceModel> services;

}
