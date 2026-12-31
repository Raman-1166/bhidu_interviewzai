package com.mahak.bhidu.controller;

import com.mahak.bhidu.dto.StatusResponse;
import com.mahak.bhidu.service.GeminiClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/status")
public class StatusController {

    private final GeminiClient geminiClient;

    public StatusController(GeminiClient geminiClient) {
        this.geminiClient = geminiClient;
    }

    @GetMapping
    public StatusResponse status() {
        boolean ready = geminiClient.isConfigured();
        return new StatusResponse(ready, ready ? "ok" : "missing_api_key");
    }
}
