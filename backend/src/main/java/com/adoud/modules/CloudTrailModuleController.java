package com.adoud.modules;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cloudtrail")
@ConditionalOnProperty(name = "adoud.modules.embedded.enabled", havingValue = "true", matchIfMissing = true)
public class CloudTrailModuleController {

    private final EmbeddedModulesService service;

    public CloudTrailModuleController(EmbeddedModulesService service) {
        this.service = service;
    }

    @GetMapping("/reports/summary")
    public Map<String, Object> summary() { return service.ctSummary(); }

    @GetMapping("/collection/status")
    public Map<String, Object> status() { return service.ctStatus(); }

    @GetMapping("/events")
    public Map<String, Object> events() { return Map.of("content", service.ctEvents()); }

    @GetMapping("/findings")
    public Map<String, Object> findings() { return Map.of("content", service.ctFindings()); }

    @GetMapping("/alerts")
    public Map<String, Object> alerts() { return Map.of("content", service.ctAlerts()); }

    @GetMapping("/rules")
    public List<Map<String, Object>> rules() { return service.ctRules(); }

    @GetMapping("/history")
    public Map<String, Object> history() { return Map.of("content", service.ctHistory()); }

    @PostMapping("/collection/start")
    public Map<String, Object> startCollection(@RequestBody(required = false) Map<String, Object> body) {
        return service.startCtCollection();
    }

    @PatchMapping("/findings/{id}/status")
    public Map<String, Object> updateFindingStatus(@PathVariable long id, @RequestBody Map<String, String> body) {
        return service.updateCtFindingStatus(id, body.getOrDefault("status", "RESOLVED"));
    }

    @PatchMapping("/rules/{ruleId}")
    public Map<String, Object> toggleRule(@PathVariable String ruleId, @RequestBody Map<String, Boolean> body) {
        return service.toggleCtRule(ruleId, Boolean.TRUE.equals(body.get("enabled")));
    }
}
