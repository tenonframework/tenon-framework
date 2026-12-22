package com.example.i18n.web;

import com.google.inject.Inject;
import org.tenonframework.web.i18n.MessageSource;
import org.tenonframework.web.mark.Controller;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.QueryParam;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Test controller exposing localized messages resolved from YAML configuration.
 *
 * @author Tang
 */
@Controller
@Path("/i18n")
public class I18nController {

    @Inject
    private MessageSource messageSource;

    /**
     * Returns messages for the locale resolved from the current request.
     * @param name the name to interpolate into the greeting
     * @return the localized payload
     */
    @GET
    @Path("/greeting")
    public Object greeting(@QueryParam("name") String name) {
        String value = name == null || name.trim().isEmpty() ? "Tenon" : name.trim();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("locale", messageSource.currentLocale().toLanguageTag());
        result.put("greeting", messageSource.getMessage("greeting", value));
        result.put("welcome", messageSource.getMessage("welcome"));
        result.put("resource", messageSource.getMessage("from.resource", value));
        result.put("missing", messageSource.getMessage("does.not.exist"));
        return result;
    }
}
