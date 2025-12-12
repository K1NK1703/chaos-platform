package ru.romanov.chaos.api.config;

import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.Constructor;
import ru.romanov.chaos.api.model.ComposeModel;

@Component
public class DockerComposeParser {

    private final Yaml yaml = new Yaml(new Constructor(ComposeModel.class, new LoaderOptions()));

    public ComposeModel parse(String content) {
        return yaml.load(content);
    }
}
