package org.tenonframework.web.adapt;

import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.multipart.Attribute;
import io.netty.handler.codec.http.multipart.DefaultHttpDataFactory;
import io.netty.handler.codec.http.multipart.FileUpload;
import io.netty.handler.codec.http.multipart.HttpPostRequestDecoder;
import io.netty.handler.codec.http.multipart.InterfaceHttpData;
import org.tenonframework.web.UploadedFile;
import org.tenonframework.web.config.MultipartConfig;
import org.tenonframework.web.context.DefaultUploadedFile;
import org.tenonframework.web.multipart.MultipartException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;

/**
 * Parses {@code multipart/form-data} requests using Netty's post request decoder.
 *
 * <p>Files at or above the configured threshold are spooled to the configured temporary
 * directory by Netty and then copied to a framework-owned temporary file. All temporary files
 * are removed through {@link MultipartData#cleanup()}; the parser does not rely on
 * {@code deleteOnExit}.</p>
 *
 * @author Tang
 */
public final class MultipartParser {

    private MultipartParser() {
    }

    /**
     * Parses the given request using the default multipart configuration.
     * @param request the aggregated request
     * @return the multipart data
     */
    public static MultipartData parse(FullHttpRequest request) {
        return parse(request, new MultipartConfig());
    }

    /**
     * Parses the given request. Non-multipart requests produce an empty snapshot.
     * @param request the aggregated request
     * @param config the multipart configuration
     * @return the multipart data
     * @throws MultipartException when uploads are disabled or a size limit is exceeded
     */
    public static MultipartData parse(FullHttpRequest request, MultipartConfig config) {
        boolean multipart = HttpPostRequestDecoder.isMultipart(request);
        MultipartData data = new MultipartData(multipart);
        if (!multipart) {
            return data;
        }
        if (!config.isEnabled()) {
            throw new MultipartException(400, "Multipart uploads are disabled");
        }
        Path directory = Paths.get(config.getLocation());
        try {
            Files.createDirectories(directory);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create multipart temp directory: " + directory, e);
        }

        DefaultHttpDataFactory factory = new DefaultHttpDataFactory(config.getFileSizeThreshold(),
                StandardCharsets.UTF_8);
        factory.setBaseDir(directory.toString());
        HttpPostRequestDecoder decoder = new HttpPostRequestDecoder(factory, request,
                StandardCharsets.UTF_8);
        long totalFileSize = 0L;
        try {
            List<InterfaceHttpData> items = decoder.getBodyHttpDatas();
            for (InterfaceHttpData item : items) {
                if (item.getHttpDataType() == InterfaceHttpData.HttpDataType.Attribute) {
                    handleAttribute(data, (Attribute) item);
                } else if (item.getHttpDataType() == InterfaceHttpData.HttpDataType.FileUpload) {
                    FileUpload upload = (FileUpload) item;
                    long size = upload.length();
                    if (config.getMaxFileSize() > 0 && size > config.getMaxFileSize()) {
                        throw new MultipartException(413, "File '" + safeFileName(upload.getFilename())
                                + "' exceeds max-file-size " + config.getMaxFileSize());
                    }
                    totalFileSize += size;
                    if (totalFileSize > config.getMaxRequestSize()) {
                        throw new MultipartException(413,
                                "Uploaded files exceed max-request-size " + config.getMaxRequestSize());
                    }
                    handleFile(data, upload, config);
                }
            }
        } catch (MultipartException e) {
            data.cleanup();
            throw e;
        } catch (IOException e) {
            data.cleanup();
            throw new IllegalStateException("Cannot parse multipart request", e);
        } finally {
            decoder.destroy();
        }
        return data;
    }

    /**
     * Adds a form attribute to the snapshot.
     * @param data the snapshot
     * @param attribute the attribute
     * @throws IOException when the value cannot be read
     */
    private static void handleAttribute(MultipartData data, Attribute attribute) throws IOException {
        data.addField(attribute.getName(), attribute.getValue());
    }

    /**
     * Adds an uploaded file to the snapshot, copying disk-backed files to a framework-owned temp file.
     * @param data the snapshot
     * @param upload the uploaded file data
     * @param config the multipart configuration
     * @throws IOException when the content cannot be read or copied
     */
    private static void handleFile(MultipartData data, FileUpload upload, MultipartConfig config)
            throws IOException {
        String fieldName = upload.getName();
        String originalName = safeFileName(upload.getFilename());
        String contentType = upload.getContentType();
        UploadedFile file;
        if (upload.isInMemory()) {
            file = new DefaultUploadedFile(fieldName, originalName, contentType, upload.get());
        } else {
            Path target = Paths.get(config.getLocation(), UUID.randomUUID() + "_" + originalName);
            Files.copy(upload.getFile().toPath(), target, StandardCopyOption.REPLACE_EXISTING);
            file = new DefaultUploadedFile(fieldName, originalName, contentType, target.toFile());
        }
        data.addFile(file);
    }

    /**
     * Returns the original file name without any client-supplied path components.
     * @param name the raw file name
     * @return the sanitized file name
     */
    private static String safeFileName(String name) {
        if (name == null || name.isEmpty()) {
            return "upload.bin";
        }
        String normalized = name.replace('\\', '/');
        int slash = normalized.lastIndexOf('/');
        String base = slash >= 0 ? normalized.substring(slash + 1) : normalized;
        return base.isEmpty() ? "upload.bin" : base;
    }
}
