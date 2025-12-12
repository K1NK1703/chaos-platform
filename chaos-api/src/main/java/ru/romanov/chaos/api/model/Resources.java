package ru.romanov.chaos.api.model;

import lombok.*;

import java.util.Map;

@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
public class Resources {

    private Map<String, String> limits;

    private Map<String, String> reservations;

}
