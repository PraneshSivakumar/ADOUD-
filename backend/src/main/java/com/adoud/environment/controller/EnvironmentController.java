package com.adoud.environment.controller;

import com.adoud.dto.ApiResponse;
import com.adoud.environment.dto.EnvironmentDto;
import com.adoud.environment.service.EnvironmentService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/environments")
public class EnvironmentController {

    private final EnvironmentService environmentService;

    public EnvironmentController(EnvironmentService environmentService) {
        this.environmentService = environmentService;
    }

    @GetMapping
    public ApiResponse<List<EnvironmentDto>> listEnvironments() {
        return ApiResponse.ok(environmentService.listEnvironments());
    }

    @GetMapping("/active")
    public ApiResponse<EnvironmentDto> getActiveEnvironment() {
        return ApiResponse.ok(environmentService.getActiveEnvironment());
    }

    @PutMapping("/active")
    public ApiResponse<EnvironmentDto> setActiveEnvironment(@RequestBody Map<String, String> body) {
        String id = body.getOrDefault("environmentId", body.getOrDefault("environmentType", "LOCALSTACK"));
        return ApiResponse.ok("Active environment switched.", environmentService.setActiveEnvironment(id));
    }

    @PostMapping("/aws/connect")
    public ApiResponse<EnvironmentDto> connectAws(@RequestBody(required = false) Map<String, String> body) {
        Map<String, String> req = body != null ? body : Map.of();
        EnvironmentDto dto = environmentService.connectAws(
            req.get("region"), req.get("accessKeyId"), req.get("secretAccessKey"), req.get("sessionToken")
        );
        return ApiResponse.ok("AWS connection check finished: " + dto.connectionStatus(), dto);
    }

    @PostMapping("/localstack/connect")
    public ApiResponse<EnvironmentDto> connectLocalStack(@RequestBody(required = false) Map<String, String> body) {
        Map<String, String> req = body != null ? body : Map.of();
        EnvironmentDto dto = environmentService.connectLocalStack(req.get("endpointUrl"), req.get("region"));
        return ApiResponse.ok("LocalStack connection check finished: " + dto.connectionStatus(), dto);
    }

    @GetMapping("/{id}/status")
    public ApiResponse<EnvironmentDto> getEnvironmentStatus(@PathVariable String id) {
        return ApiResponse.ok(environmentService.getStatus(id));
    }
}
