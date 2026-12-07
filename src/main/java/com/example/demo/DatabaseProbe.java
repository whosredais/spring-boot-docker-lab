package com.example.demo;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** Vérification JDBC facultative pour la dernière étape du lab. */
@Component
@ConditionalOnProperty(prefix = "lab.database", name = "enabled", havingValue = "true")
public class DatabaseProbe implements ApplicationRunner {
    private static final Logger LOGGER = LoggerFactory.getLogger(DatabaseProbe.class);
    private final Environment environment;

    public DatabaseProbe(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        try (Connection connection = DriverManager.getConnection(
                environment.getRequiredProperty("spring.datasource.url"),
                environment.getRequiredProperty("spring.datasource.username"),
                environment.getRequiredProperty("spring.datasource.password"));
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("SELECT 1")) {
            if (!result.next() || result.getInt(1) != 1) {
                throw new IllegalStateException("Échec de la vérification JDBC");
            }
            LOGGER.info("PostgreSQL : SELECT 1 = 1, connexion JDBC validée");
        }
    }
}
