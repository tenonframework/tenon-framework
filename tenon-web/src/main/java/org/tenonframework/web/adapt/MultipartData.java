package org.tenonframework.web.adapt;

import org.tenonframework.web.UploadedFile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Snapshot of a parsed {@code multipart/form-data} request: form fields and uploaded files.
 *
 * @author Tang
 */
public final class MultipartData {

    private final Map<String, String> formFields = new LinkedHashMap<>();
    private final Map<String, List<UploadedFile>> files = new LinkedHashMap<>();
    private final List<UploadedFile> allFiles = new ArrayList<>();
    private final boolean multipart;

    /**
     * Creates a MultipartData.
     * @param multipart whether the source request was multipart
     */
    public MultipartData(boolean multipart) {
        this.multipart = multipart;
    }

    /**
     * Returns whether the source request was {@code multipart/form-data}.
     * @return {@code true} when multipart
     */
    public boolean isMultipart() {
        return multipart;
    }

    /**
     * Adds a form field.
     * @param name the field name
     * @param value the field value
     */
    public void addField(String name, String value) {
        formFields.put(name, value);
    }

    /**
     * Adds an uploaded file under its form field name.
     * @param file the uploaded file
     */
    public void addFile(UploadedFile file) {
        files.computeIfAbsent(file.name(), key -> new ArrayList<>()).add(file);
        allFiles.add(file);
    }

    /**
     * Returns all form fields.
     * @return the form fields
     */
    public Map<String, String> getFormFields() {
        return Collections.unmodifiableMap(formFields);
    }

    /**
     * Returns a form field value.
     * @param name the field name
     * @return the value, or {@code null} when absent
     */
    public String formField(String name) {
        return formFields.get(name);
    }

    /**
     * Returns all uploaded files.
     * @return the files
     */
    public List<UploadedFile> getFiles() {
        return Collections.unmodifiableList(allFiles);
    }

    /**
     * Returns uploaded files bound to a form field name.
     * @param name the field name
     * @return the files, never {@code null}
     */
    public List<UploadedFile> getFiles(String name) {
        List<UploadedFile> found = files.get(name);
        return found == null ? Collections.emptyList() : Collections.unmodifiableList(found);
    }

    /**
     * Returns the first uploaded file bound to a form field name.
     * @param name the field name
     * @return the file, or {@code null} when absent
     */
    public UploadedFile getFile(String name) {
        List<UploadedFile> found = files.get(name);
        return found == null || found.isEmpty() ? null : found.get(0);
    }

    /**
     * Deletes all disk-backed temporary files.
     */
    public void cleanup() {
        for (UploadedFile file : allFiles) {
            file.delete();
        }
    }
}
