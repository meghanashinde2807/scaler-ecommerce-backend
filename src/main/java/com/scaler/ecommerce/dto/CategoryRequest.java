
package com.scaler.ecommerce.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(

        @NotBlank(message = "Category name is required")
        String name,

        @Size(max = 500, message = "Description cannot exceed 500 characters")
        String description

) {}
