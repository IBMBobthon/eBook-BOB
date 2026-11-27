package com.bob.ebookstore;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class EbookstoreApplication {

    public static void main(String[] args) {
        SpringApplication.run(EbookstoreApplication.class, args);
    }
}
