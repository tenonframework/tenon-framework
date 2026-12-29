package com.example.swagger;

import io.swagger.v3.oas.annotations.ExternalDocumentation;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Demonstrates {@code @OpenAPIDefinition} supplying document-level metadata that is not
 * explicitly configured under {@code doc.swagger.*} in {@code config.yml}.
 *
 * <p>Explicit {@code doc.swagger.*} values (such as {@code title}, {@code summary} and
 * {@code version}) take precedence over the annotation's {@code info} attributes.</p>
 *
 * @author Tang
 */
@OpenAPIDefinition(
        externalDocs = @ExternalDocumentation(
                url = "https://spec.openapis.org/oas/v3.1.0",
                description = "OpenAPI 3.1.0 specification"),
        tags = {
                @Tag(name = "books", description = "Catalog operations for books"),
                @Tag(name = "internal", description = "Internal diagnostics (excluded from the document)")
        })
public class OpenApiMetadata {
}
