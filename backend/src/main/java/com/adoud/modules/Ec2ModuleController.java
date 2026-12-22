package com.adoud.modules;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ec2")
@ConditionalOnProperty(name = "adoud.modules.embedded.enabled", havingValue = "true", matchIfMissing = true)
public class Ec2ModuleController {

    private final EmbeddedModulesService service;

    public Ec2ModuleController(EmbeddedModulesService service) {
        this.service = service;
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard() { return service.ec2Dashboard(); }

    @GetMapping("/connection/status")
    public Map<String, Object> connectionStatus() { return service.ec2ConnectionStatus(); }

    @GetMapping("/instances")
    public List<Map<String, Object>> instances() { return service.ec2Instances(); }

    @GetMapping("/security-groups")
    public List<Map<String, Object>> securityGroups() { return service.ec2SecGroups(); }

    @GetMapping("/findings")
    public List<Map<String, Object>> findings() { return service.ec2Findings(); }

    @GetMapping("/scans/history")
    public List<Map<String, Object>> scansHistory() { return service.ec2Scans(); }

    @PostMapping("/scan")
    public Map<String, Object> scan(@RequestBody(required = false) Map<String, Object> body) {
        return service.runEc2Scan();
    }

    @PostMapping("/findings/{id}/verify")
    public Map<String, Object> verify(@PathVariable long id) {
        return service.updateEc2FindingStatus(id, "RESOLVED");
    }

    @PutMapping("/findings/{id}/status")
    public Map<String, Object> updateStatus(@PathVariable long id, @RequestBody Map<String, String> body) {
        return service.updateEc2FindingStatus(id, body.getOrDefault("status", "RESOLVED"));
    }
}
