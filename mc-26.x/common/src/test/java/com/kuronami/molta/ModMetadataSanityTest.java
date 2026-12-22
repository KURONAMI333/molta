package com.kuronami.molta;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModMetadataSanityTest {
    @Test
    void gradlePropertiesDeclareMolta() throws Exception {
        Path propertiesPath = Path.of("gradle.properties");
        if (!Files.exists(propertiesPath)) {
            propertiesPath = Path.of("../gradle.properties");
        }
        if (!Files.exists(propertiesPath)) {
            propertiesPath = Path.of("mod-183-molta/gradle.properties");
        }
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(propertiesPath)) {
            properties.load(input);
        }
        assertEquals("molta", properties.getProperty("mod_id"));
        assertEquals("Molta", properties.getProperty("mod_name"));
    }
}
