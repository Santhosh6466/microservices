package com.microservices.ecomorderservice.config;

import feign.Logger;
import feign.Retryer;
import feign.codec.ErrorDecoder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class customFeignConfig {
    @Bean
    public Logger.Level feignLoggerLevel(){
        return Logger.Level.FULL;
    }

    @Bean
    public Retryer retryer() {
        return new Retryer.Default(
                1000,  // Initial interval: 1 second
                3000,  // Maximum interval  : 3 seconds
                3      // Maximum attempts
        );
    }

        @Bean
        public ErrorDecoder errorDecoder() {
            return new CustomErrorDecoder();
        }
}
