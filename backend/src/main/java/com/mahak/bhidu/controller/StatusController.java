
package com.mahak.bhidu.controller;

import com.mahak.bhidu.dto.StatusResponse;
import com.mahak.bhidu.service.OpenRouterClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/status")
public class StatusController {

    private final OpenRouterClient openRouterClient;

    public StatusController(OpenRouterClient openRouterClient) {
        this.openRouterClient = openRouterClient;
    }

    @GetMapping
    public StatusResponse status() {
        boolean ready = openRouterClient.isConfigured();
        return new StatusResponse(ready, ready ? "ok" : "missing_api_key");
    }
}
