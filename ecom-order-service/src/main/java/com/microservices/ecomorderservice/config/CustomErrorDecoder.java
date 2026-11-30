package com.microservices.ecomorderservice.config;
import com.microservices.ecomorderservice.exception.ProductNotFoundException;
import feign.Response;
import feign.codec.ErrorDecoder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;



public class CustomErrorDecoder implements ErrorDecoder {

    @Override
    public Exception decode(String methodKey, Response response) {

        if (response.status() == 404) {
            return new ProductNotFoundException(
                    "Product not found"
            );
        }

        if (response.status() == 500) {
            return new ProductNotFoundException(
                    "Product service internal error"
            );
        }

        return new ErrorDecoder.Default()
                .decode(methodKey, response);
    }
}