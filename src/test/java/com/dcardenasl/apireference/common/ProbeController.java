package com.dcardenasl.apireference.common;

import com.dcardenasl.apireference.common.web.ListQuery;
import com.dcardenasl.apireference.common.web.PageResponse;
import com.dcardenasl.apireference.common.web.Patch;
import com.dcardenasl.apireference.common.web.PatchSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Throwaway endpoints that exercise the shared error, JSON and listing code from MockMvc tests. */
@RestController
@RequestMapping("/probe")
class ProbeController {

    record Item(
            @NotBlank @Size(min = 2, max = 5) String name,
            @Min(0) Integer priceCents) {}

    record Counter(int amount) {}

    record ItemPatch(Patch<String> name, Patch<String> description) {}

    @GetMapping("/items/{id}")
    Map<String, String> get(@PathVariable UUID id) {
        return Map.of("id", id.toString());
    }

    @PostMapping("/items")
    Item create(@Valid @RequestBody Item item) {
        return item;
    }

    @PostMapping("/counters")
    Counter count(@RequestBody Counter counter) {
        return counter;
    }

    @PatchMapping("/items/{id}")
    Map<String, Object> patch(@PathVariable UUID id, @RequestBody ItemPatch patch) {
        PatchSupport.requireAny(patch.name(), patch.description());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("name_present", PatchSupport.isPresent(patch.name()));
        out.put("description_present", PatchSupport.isPresent(patch.description()));
        out.put(
                "description_null",
                PatchSupport.isPresent(patch.description())
                        && patch.description().isNull());
        return out;
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    Map<String, String> admin() {
        return Map.of("area", "admin");
    }

    @GetMapping("/boom")
    String boom() {
        throw new IllegalStateException("select * from secrets at /home/app/Secret.java");
    }

    @GetMapping("/typed")
    String typed(@RequestParam int number) {
        return "ok";
    }

    @GetMapping("/list")
    PageResponse<String> list(
            @RequestParam(required = false) String page,
            @RequestParam(name = "per_page", required = false) String perPage,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String role) {
        ListQuery query = ListQuery.parse(page, perPage, sort, q, Set.of("name", "created_at"), "-created_at");
        Map<String, String> filters = new LinkedHashMap<>();
        filters.put("role", role);
        return PageResponse.of(List.of(), query, 45, "/probe/list", filters);
    }
}
