package org.example.scenariorunner;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestClient;

import java.time.ZoneId;
import java.util.TimeZone;

@SpringBootApplication
public class ScenarioRunnerApplication {

    static {
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of("UTC")));
    }

    public static void main(String[] args) {
        SpringApplication.run(ScenarioRunnerApplication.class, args);
    }

    @Bean
    RestClient restClient(RestClient.Builder builder, @Value("${sim.base-url}") String baseUrl) {
        var rf = new org.springframework.http.client.JdkClientHttpRequestFactory();
        return builder
                .requestFactory(rf)
                .baseUrl(baseUrl)
                .build();
    }

}
