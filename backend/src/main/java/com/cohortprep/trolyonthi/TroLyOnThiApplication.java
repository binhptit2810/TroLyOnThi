package com.cohortprep.trolyonthi;

import com.cohortprep.trolyonthi.auth.AdminBootstrapProperties;
import com.cohortprep.trolyonthi.auth.BrevoProperties;
import com.cohortprep.trolyonthi.auth.EmailVerificationProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({
        AdminBootstrapProperties.class,
        BrevoProperties.class,
        EmailVerificationProperties.class
})
public class TroLyOnThiApplication {

    public static void main(String[] args) {
        SpringApplication.run(TroLyOnThiApplication.class, args);
    }
}
