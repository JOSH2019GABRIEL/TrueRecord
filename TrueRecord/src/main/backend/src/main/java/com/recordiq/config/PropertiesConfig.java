package com.recordiq.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationPropertiesScan
@EnableConfigurationProperties({JwtProperties.class, LicensingProperties.class, ImportProperties.class})
public class PropertiesConfig {
}
