package com.flownex.auth.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UpdateUserRequest(
        @NotBlank
        @Size(max = 100)
        String displayName,

        @NotBlank
        @Pattern(regexp = "ACTIVE|INACTIVE")
        String status,

        @NotEmpty
        @Size(max = 3)
        List<@Pattern(regexp = "^[A-Z][A-Z_]{1,63}$") String> roleCodes,

        @Size(min = 8, max = 72)
        String password
) {
}
