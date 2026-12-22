package com.dcardenasl.apireference.export;

import java.util.UUID;

/** Optional filters of {@code createProductExport}; an absent or empty body means no filter. */
public record ExportRequest(UUID categoryId, Boolean active) {}
