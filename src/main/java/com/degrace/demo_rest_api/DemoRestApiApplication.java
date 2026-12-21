// Package racine de l'application
package com.degrace.demo_rest_api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Point d'entrée de l'application Spring Boot.
 * <p>
 * {@code @SpringBootApplication} active la configuration automatique, le scan des composants
 * du package racine et ses sous-packages.
 * {@code @ConfigurationPropertiesScan} enregistre les classes de propriétés typées (AppProperties).
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class DemoRestApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(DemoRestApiApplication.class, args);
    }

}
