package org.tenonframework.core.source;

import org.tenonframework.core.tool.Assert;

/**
 * Factory that resolves a location string into a Resource.
 *
 * @author Tang
 */
public class ResourceLoader {

    /**
     * Resolves a location string into a Resource.
     * @param location the location
     * @return the result
     */
    public Resource getResource(String location) {
        Assert.hasText(location, "location must not be empty");
        if (location.startsWith("classpath:")) {
            return new ClassPathResource(location.substring("classpath:".length()));
        }
        return new ClassPathResource(location);
    }
}
