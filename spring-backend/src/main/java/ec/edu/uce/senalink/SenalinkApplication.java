package ec.edu.uce.senalink;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SenalinkApplication {
    public static void main(String[] args) {
        SpringApplication.run(SenalinkApplication.class, args);
    }
}
