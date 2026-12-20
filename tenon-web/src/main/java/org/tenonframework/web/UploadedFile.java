package org.tenonframework.web;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;

/**
 * A file received through a {@code multipart/form-data} request.
 *
 * <p>Files at or above the configured {@code file-size-threshold} are spooled to a temporary file
 * by the framework; a threshold of zero means every file is spooled. The {@link #bytes()} and
 * {@link #inputStream()} methods work for both storage modes, but {@link #bytes()} loads the
 * whole content into memory and should be used only for small files.</p>
 *
 * @author Tang
 */
public interface UploadedFile {

    /**
     * Returns the form field name of this file.
     * @return the field name
     */
    String name();

    /**
     * Returns the original file name supplied by the client.
     * @return the original file name
     */
    String originalName();

    /**
     * Returns the content type supplied by the client.
     * @return the content type, or {@code null} when absent
     */
    String contentType();

    /**
     * Returns the file size in bytes.
     * @return the size
     */
    long size();

    /**
     * Returns whether no content was uploaded.
     * @return {@code true} when the file is empty
     */
    default boolean isEmpty() {
        return size() == 0;
    }

    /**
     * Returns the file content as a byte array.
     * @return the content
     * @throws IOException when a disk-backed file cannot be read
     */
    byte[] bytes() throws IOException;

    /**
     * Opens a stream over the file content. The caller must close the stream.
     * @return the input stream
     * @throws IOException when a disk-backed file cannot be opened
     */
    InputStream inputStream() throws IOException;

    /**
     * Copies the uploaded content to the given destination, replacing an existing file.
     * @param destination the destination file
     * @throws IOException when the copy fails
     */
    void transferTo(File destination) throws IOException;

    /**
     * Deletes the temporary file when this upload is disk-backed. In-memory uploads are unaffected.
     */
    void delete();
}
