package com.flownex.auth.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class RbacDtos {

    private RbacDtos() {
    }

    public record CreateRoleRequest(
            @NotBlank
            @Size(max = 32)
            String code,

            @NotBlank
            @Size(max = 100)
            String name
    ) {
    }

    public record RenameRoleRequest(
            @NotBlank
            @Size(max = 100)
            String name
    ) {
    }

    public record UpdateRoleResourcesRequest(
            @NotNull
            List<String> resourceCodes
    ) {
    }
}
