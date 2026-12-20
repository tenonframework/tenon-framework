package org.tenonframework.web.adapt;

import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.multipart.Attribute;
import io.netty.handler.codec.http.multipart.DefaultHttpDataFactory;
import io.netty.handler.codec.http.multipart.FileUpload;
import io.netty.handler.codec.http.multipart.HttpPostRequestDecoder;
import io.netty.handler.codec.http.multipart.InterfaceHttpData;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.web.UploadedFile;
import org.tenonframework.web.context.DefaultUploadedFile;

import java.io.File;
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
 * <p>Uploads up to {@link #MEMORY_THRESHOLD} are kept in memory; larger ones are spooled to a
 * temporary directory. Temporary files are removed through {@link MultipartData#cleanup()}.</p>
 *
 * @author Tang
 */
public final class MultipartParser {

    /** Uploads smaller than this size (1 MB) are kept in memory. */
    public static final long MEMORY_THRESHOLD = 1024L * 1024L;

    private static final Log LOG = LogFactory.getLog(MultipartParser.class);
    private static final String TEMP_DIR = System.getProperty("java.io.tmpdir")
            + File.separator + "tenon-upload";

    private MultipartParser() {
    }

    /**
     * Parses the given request. Non-multipart requests produce an empty snapshot.
     * @param request the aggregated request
     * @return the multipart data
     */
    public static MultipartData parse(FullHttpRequest request) {
        boolean multipart = HttpPostRequestDecoder.isMultipart(request);
        MultipartData data = new MultipartData(multipart);
        if (!multipart) {
            return data;
        }
        DefaultHttpDataFactory factory = new DefaultHttpDataFactory(MEMORY_THRESHOLD,
                StandardCharsets.UTF_8);
        factory.setBaseDir(tempDirectory());
        factory.setDeleteOnExit(true);
        HttpPostRequestDecoder decoder = new HttpPostRequestDecoder(factory, request,
                StandardCharsets.UTF_8);
        try {
            List<InterfaceHttpData> items = decoder.getBodyHttpDatas();
            for (InterfaceHttpData item : items) {
                if (item.getHttpDataType() == InterfaceHttpData.HttpDataType.Attribute) {
                    handleAttribute(data, (Attribute) item);
                } else if (item.getHttpDataType() == InterfaceHttpData.HttpDataType.FileUpload) {
                    handleFile(data, (FileUpload) item);
                }
            }
        } catch (IOException e) {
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
     * @throws IOException when the content cannot be read or copied
     */
    private static void handleFile(MultipartData data, FileUpload upload) throws IOException {
        String fieldName = upload.getName();
        String originalName = safeFileName(upload.getFilename());
        String contentType = upload.getContentType();
        UploadedFile file;
        if (upload.isInMemory()) {
            file = new DefaultUploadedFile(fieldName, originalName, contentType, upload.get());
        } else {
            Path target = Paths.get(tempDirectory(), UUID.randomUUID() + "_" + originalName);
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

    /**
     * Returns the temporary directory, creating it when necessary.
     * @return the directory path
     */
    private static String tempDirectory() {
        File dir = new File(TEMP_DIR);
        if (!dir.exists() && !dir.mkdirs()) {
            LOG.warn("Cannot create multipart temp directory: " + TEMP_DIR);
        }
        return TEMP_DIR;
    }
}
