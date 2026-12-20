package org.tenonframework.web.context;

import org.tenonframework.web.UploadedFile;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * Default {@link UploadedFile} implementation backed by either an in-memory byte array or a
 * temporary file on disk.
 *
 * @author Tang
 */
public final class DefaultUploadedFile implements UploadedFile {

    private final String name;
    private final String originalName;
    private final String contentType;
    private final byte[] memoryContent;
    private final File diskContent;
    private final long size;

    /**
     * Creates an in-memory upload.
     * @param name the form field name
     * @param originalName the original file name
     * @param contentType the content type
     * @param content the file content
     */
    public DefaultUploadedFile(String name, String originalName, String contentType, byte[] content) {
        this.name = name;
        this.originalName = originalName;
        this.contentType = contentType;
        this.memoryContent = content == null ? new byte[0] : content;
        this.diskContent = null;
        this.size = this.memoryContent.length;
    }

    /**
     * Creates a disk-backed upload.
     * @param name the form field name
     * @param originalName the original file name
     * @param contentType the content type
     * @param file the temporary file holding the content
     */
    public DefaultUploadedFile(String name, String originalName, String contentType, File file) {
        this.name = name;
        this.originalName = originalName;
        this.contentType = contentType;
        this.memoryContent = null;
        this.diskContent = file;
        this.size = file == null ? 0 : file.length();
    }

    /**
     * Returns the form field name.
     * @return the field name
     */
    @Override
    public String name() {
        return name;
    }

    /**
     * Returns the original file name.
     * @return the original file name
     */
    @Override
    public String originalName() {
        return originalName;
    }

    /**
     * Returns the content type.
     * @return the content type
     */
    @Override
    public String contentType() {
        return contentType;
    }

    /**
     * Returns the file size in bytes.
     * @return the size
     */
    @Override
    public long size() {
        return size;
    }

    /**
     * Returns the file content as a byte array. For disk-backed uploads this reads the whole
     * temporary file into memory; prefer {@link #inputStream()} for large files.
     * @return the content
     * @throws IOException when a disk-backed file cannot be read
     */
    @Override
    public byte[] bytes() throws IOException {
        return memoryContent != null ? memoryContent : Files.readAllBytes(diskContent.toPath());
    }

    /**
     * Opens a stream over the file content.
     * @return the input stream
     * @throws IOException when a disk-backed file cannot be opened
     */
    @Override
    public InputStream inputStream() throws IOException {
        return memoryContent != null
                ? new ByteArrayInputStream(memoryContent)
                : new FileInputStream(diskContent);
    }

    /**
     * Copies the content to the given destination.
     * @param destination the destination file
     * @throws IOException when the copy fails
     */
    @Override
    public void transferTo(File destination) throws IOException {
        File parent = destination.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Cannot create destination directory: " + parent);
        }
        if (memoryContent != null) {
            Files.write(destination.toPath(), memoryContent);
        } else {
            Files.copy(diskContent.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /**
     * Deletes the temporary file for a disk-backed upload.
     */
    @Override
    public void delete() {
        if (diskContent != null && diskContent.exists() && !diskContent.delete()) {
            diskContent.deleteOnExit();
        }
    }
}
