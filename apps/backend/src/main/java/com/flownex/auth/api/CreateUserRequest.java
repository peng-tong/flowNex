package com.flownex.auth.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateUserRequest(
        @NotBlank
        @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9._-]{2,63}$")
        String username,

        @NotBlank
        @Size(max = 100)
        String displayName,

        @NotBlank
        @Size(min = 8, max = 72)
        String password,

        @NotEmpty
        @Size(max = 3)
        List<@Pattern(regexp = "^[A-Z][A-Z_]{1,63}$") String> roleCodes
) {
}
