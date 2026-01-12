package br.com.assinaturas.controller;

import br.com.assinaturas.service.SchedulerService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/scheduler")
@RequiredArgsConstructor
@Tag(name = "Scheduler", description = "Endpoints para controle do scheduler")
@SecurityRequirement(name = "bearerAuth")
public class SchedulerController {

    private final SchedulerService schedulerService;

    @PostMapping("/renewal/trigger")
    @PreAuthorize("hasAuthority('SCOPE_write:subscriptions')")
    public ResponseEntity<Map<String, String>> triggerRenewal() {
        try {
            schedulerService.triggerRenewalProcess();
            Map<String, String> response = new HashMap<>();
            response.put("status", "success");
            response.put("message", "Processamento de renovação executado com sucesso");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            Map<String, String> response = new HashMap<>();
            response.put("status", "error");
            response.put("message", e.getMessage());
            return ResponseEntity.internalServerError().body(response);
        }
    }
}
