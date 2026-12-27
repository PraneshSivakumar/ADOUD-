package com.adoud.modules;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/cloudwatch")
@ConditionalOnProperty(name = "adoud.modules.embedded.enabled", havingValue = "true", matchIfMissing = true)
public class CloudWatchModuleController {

    private final EmbeddedModulesService service;

    public CloudWatchModuleController(EmbeddedModulesService service) {
        this.service = service;
    }

    @GetMapping("/dashboard/overview")
    public Map<String, Object> overview() { return service.cwOverview(); }

    @GetMapping("/dashboard/health")
    public Map<String, Object> health() { return service.cwHealth(); }

    @GetMapping("/resources")
    public List<Map<String, Object>> resources() { return service.cwResources(); }

    @GetMapping("/anomalies")
    public Map<String, Object> anomalies() { return Map.of("items", service.cwAnomalies()); }

    @GetMapping("/alerts")
    public Map<String, Object> alerts() { return Map.of("items", service.cwAlerts()); }

    @GetMapping("/findings")
    public Map<String, Object> findings() { return Map.of("items", service.cwFindings()); }

    @GetMapping("/monitoring/runs")
    public Map<String, Object> runs() { return Map.of("items", service.cwRuns()); }

    @PostMapping("/anomalies/evaluate")
    public Map<String, Object> evaluate(@RequestBody(required = false) Map<String, Object> body) {
        return service.evaluateCwAnomalies();
    }

    @PatchMapping("/alerts/{id}/status")
    public Map<String, Object> updateAlertStatus(@PathVariable long id, @RequestBody Map<String, String> body) {
        return service.updateCwAlertStatus(id, body.getOrDefault("status", "ACKNOWLEDGED"));
    }

    @PatchMapping("/findings/{id}/status")
    public Map<String, Object> updateFindingStatus(@PathVariable long id, @RequestBody Map<String, String> body) {
        return service.updateCwFindingStatus(id, body.getOrDefault("status", "RESOLVED"));
    }
}
