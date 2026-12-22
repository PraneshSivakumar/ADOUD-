package com.adoud.modules;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/iam")
@ConditionalOnProperty(name = "adoud.modules.embedded.enabled", havingValue = "true", matchIfMissing = true)
public class IamModuleController {

    private final EmbeddedModulesService service;

    public IamModuleController(EmbeddedModulesService service) {
        this.service = service;
    }

    @GetMapping("/overview")
    public Map<String, Object> overview() { return service.iamOverview(); }

    @GetMapping("/users")
    public List<Map<String, Object>> users() { return service.iamUsers(); }

    @GetMapping("/groups")
    public List<Map<String, Object>> groups() { return service.iamGroups(); }

    @GetMapping("/roles")
    public List<Map<String, Object>> roles() { return service.iamRoles(); }

    @GetMapping("/policies")
    public List<Map<String, Object>> policies() { return service.iamPolicies(); }

    @GetMapping("/findings")
    public List<Map<String, Object>> findings() { return service.iamFindings(); }

    @GetMapping("/scans")
    public List<Map<String, Object>> scans() { return service.iamScans(); }

    @PostMapping("/scans")
    public Map<String, Object> startScan(@RequestBody(required = false) Map<String, Object> body) {
        return service.runIamScan();
    }

    @PatchMapping("/findings/{id}/status")
    public Map<String, Object> updateStatus(@PathVariable String id, @RequestBody Map<String, String> body) {
        return service.updateIamFindingStatus(id, body.getOrDefault("status", "RESOLVED"));
    }
}
