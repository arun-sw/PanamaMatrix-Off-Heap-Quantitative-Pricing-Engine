
package com.panama.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class AppConfig {

    /**
     * HTTP client used for external market-data API requests.
     */
    @Bean
    public HttpClient marketHttpClient() {

        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }


    @Bean
    public ObjectMapper objectMapper() {

        return new ObjectMapper();
    }
}
