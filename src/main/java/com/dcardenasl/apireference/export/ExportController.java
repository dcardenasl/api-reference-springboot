package com.dcardenasl.apireference.export;

import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Product exports and their jobs, open to any authenticated user (Annex A.5). */
@RestController
public class ExportController {

    private static final String JOBS = "/api/v1/jobs";
    private static final MediaType CSV = MediaType.parseMediaType("text/csv;charset=UTF-8");

    private final ExportService service;

    public ExportController(ExportService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/products/exports")
    public ResponseEntity<JobView> createProductExport(
            @AuthenticationPrincipal Jwt jwt, @RequestBody(required = false) ExportRequest request) {
        JobView job = service.create(actor(jwt), request);
        return ResponseEntity.accepted()
                .location(URI.create(JOBS + "/" + job.id()))
                .body(job);
    }

    @GetMapping(JOBS + "/{id}")
    public JobView getJob(Authentication authentication, @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.get(id, actor(jwt), isAdmin(authentication));
    }

    @GetMapping(JOBS + "/{id}/result")
    public ResponseEntity<byte[]> getJobResult(
            Authentication authentication, @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        String csv = service.result(id, actor(jwt), isAdmin(authentication));
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"products-" + id + ".csv\"")
                .body(ProductCsv.bytes(csv));
    }

    private static boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }

    private static UUID actor(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
