package com.dailycollection.security;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record SecurityProperties(Cors cors) {

    public record Cors(List<String> allowedOrigins) {
    }
}
