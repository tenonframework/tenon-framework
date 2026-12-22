package com.example.validator.web;

import org.tenonframework.web.mark.Controller;

import jakarta.validation.Valid;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Test controller whose method parameters carry JSR-303 constraints.
 *
 * @author Tang
 */
@Controller
@Path("/validate")
public class ValidationController {

    /**
     * Validates a cascaded request body.
     * @param form the form, validated with {@code @Valid}
     * @return a map echoing the accepted values
     */
    @POST
    @Path("/user")
    public Object create(@Valid UserForm form) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("name", form == null ? null : form.getName());
        result.put("age", form == null ? 0 : form.getAge());
        return result;
    }
}
