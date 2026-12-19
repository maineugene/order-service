package com.innowise.orderservice.client;

import com.innowise.orderservice.dto.UserDto;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "user-service", url = "${user-service.url}")
public interface UserServiceClient {

    @GetMapping("/api/users/{id}")
    @CircuitBreaker(name = "userServiceBreaker", fallbackMethod = "fallbackGetUserById")
    UserDto getUserById(@PathVariable("id") Long id);

    default UserDto fallbackGetUserById(Long id, Throwable throwable) {
        return new UserDto(id, "unknown@example.com", "Unknown", "Unknown", null, false);
    }
}
