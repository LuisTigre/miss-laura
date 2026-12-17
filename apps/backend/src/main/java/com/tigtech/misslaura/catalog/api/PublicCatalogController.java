package com.tigtech.misslaura.catalog.api;

import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/public/services")
@Tag(name = "Public booking")
@SecurityRequirements
public class PublicCatalogController {

    private final CatalogService catalog;

    public PublicCatalogController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    @Operation(summary = "Active services, in the order the owner chose")
    public List<PublicServiceResponse> services() {
        return catalog.listActive().stream().map(PublicServiceResponse::from).toList();
    }

    @GetMapping("/{slug}")
    @Operation(summary = "One active service by its booking-link slug")
    public PublicServiceResponse service(@PathVariable String slug) {
        return catalog.findActiveBySlug(slug)
                .map(PublicServiceResponse::from)
                .orElseThrow(() -> ApplicationException.notFound("This service is not available."));
    }
}
