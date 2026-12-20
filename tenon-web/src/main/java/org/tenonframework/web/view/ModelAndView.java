package org.tenonframework.web.view;

import java.util.HashMap;
import java.util.Map;

/**
 * Lightweight holder for a view name and its model attributes.
 *
 * @author Tang
 */
public final class ModelAndView {

    private final Map<String, Object> model = new HashMap<>();
    private String viewName;

    /**
     * Creates a new ModelAndView.
     */
    public ModelAndView() {
    }

    /**
     * Creates a new ModelAndView.
     * @param viewName the viewName
     */
    public ModelAndView(String viewName) {
        this.viewName = viewName;
    }

    /**
     * Adds an attribute to the model.
     * @param key the key
     * @param value the value
     * @return the result
     */
    public ModelAndView addObject(String key, Object value) {
        model.put(key, value);
        return this;
    }

    public Map<String, Object> getModel() {
        return model;
    }

    /**
     * Returns the view name.
     * @return the result
     */
    public String getViewName() {
        return viewName;
    }

    /**
     * Sets the view name.
     * @param viewName the viewName
     */
    public void setViewName(String viewName) {
        this.viewName = viewName;
    }
}
