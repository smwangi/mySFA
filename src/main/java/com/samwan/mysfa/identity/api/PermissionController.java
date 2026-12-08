package com.samwan.mysfa.identity.api;

import com.samwan.mysfa.shared.security.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The catalog of permissions that user groups can grant. */
@RestController
@RequestMapping("/api/v1/permissions")
@Tag(name = "User groups")
public class PermissionController {

    public record PermissionResponse(Permission name, String description) {}

    @GetMapping
    @Operation(summary = "List the permissions groups can grant")
    public List<PermissionResponse> list() {
        return Arrays.stream(Permission.values()).map(p -> new PermissionResponse(p, p.description())).toList();
    }
}
