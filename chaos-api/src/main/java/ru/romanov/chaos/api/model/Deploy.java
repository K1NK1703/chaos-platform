package ru.romanov.chaos.api.model;

import lombok.*;

@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
public class Deploy {

    private Integer replicas;

    private Resources resources;

}
