package com.cohortprep.trolyonthi;

import com.cohortprep.trolyonthi.auth.AdminBootstrapProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AdminBootstrapProperties.class)
public class TroLyOnThiApplication {

    public static void main(String[] args) {
        SpringApplication.run(TroLyOnThiApplication.class, args);
    }
}
