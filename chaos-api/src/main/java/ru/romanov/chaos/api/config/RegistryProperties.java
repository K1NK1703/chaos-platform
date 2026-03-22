package ru.romanov.chaos.api.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "chaos.registry")
public class RegistryProperties {

    private String url;
    private String username;
    private String password;
    private String secretName;

}
