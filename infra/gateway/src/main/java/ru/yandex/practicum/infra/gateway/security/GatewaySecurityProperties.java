package ru.yandex.practicum.infra.gateway.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties("app.security")
public record GatewaySecurityProperties(List<Account> users, List<String> allowedOrigins) {

    public record Account(String username, String password, List<String> roles) {
    }
}
