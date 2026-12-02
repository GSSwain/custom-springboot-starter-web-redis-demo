package io.github.gsswain.demo.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record Item(
    @NotBlank(message = "id must not be blank") String id,
    @NotBlank(message = "name must not be blank") String name,
    @Positive(message = "priceCents must be positive") long priceCents) {}
