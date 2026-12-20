package com.example.mvc.service;

import com.example.mvc.aop.Audit;
import org.tenonframework.ioc.mark.Component;

/**
 * Class-level custom annotation example.
 *
 * @author Tang
 */
@Component
@Audit("class-level")
public class AuditService {

    /**
     * Returns a payload from a class-level advised bean.
     * @return the payload
     */
    public String describe() {
        return "audited";
    }
}
