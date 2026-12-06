package com.savyint.ob.tpp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("cms.bootstrap")
public record BootstrapProperties(String username, String email, String password) { }
