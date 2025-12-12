package ru.romanov.chaos.api.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.springframework.stereotype.Component;
import ru.romanov.chaos.api.model.ComposeModel;

import java.io.IOException;

@Component
public class DockerComposeParser {

    private final ObjectMapper mapper;

    public DockerComposeParser() {
        this.mapper = new ObjectMapper(new YAMLFactory());
        mapper.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    public ComposeModel parse(String content) throws IOException {
        return mapper.readValue(content, ComposeModel.class);
    }
}
