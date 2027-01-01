package com.mahak.bhidu.controller;

import com.mahak.bhidu.service.DomainCatalogService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/domains")
public class DomainController {

    private final DomainCatalogService domainCatalogService;

    public DomainController(DomainCatalogService domainCatalogService) {
        this.domainCatalogService = domainCatalogService;
    }

    @GetMapping
    public List<DomainCatalogService.DomainSummary> list() {
        return domainCatalogService.listSummaries();
    }
}
