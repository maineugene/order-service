package com.innowise.orderservice.dto;

import java.time.LocalDate;

public record UserDto(
        Long id,
        String email,
        String surname,
        String name,
        LocalDate birthDate,
        boolean active
) {
}
