package com.example.web.download;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import org.tenonframework.web.Response;
import org.tenonframework.web.adapt.RawBody;
import org.tenonframework.web.adapt.StreamBody;
import org.tenonframework.web.mark.Controller;

import java.io.ByteArrayInputStream;
import java.util.Collections;
import java.util.Map;

/**
 * Controller exposing every supported way of returning a file from a route.
 *
 * @author Tang
 */
@Controller
@Path("/download")
public class DownloadController {

    /** @return a small in-memory download with a non-ASCII file name */
    @GET
    @Path("/raw")
    public RawBody raw() {
        return RawBody.download(DownloadFixtures.RAW, "报告 2026.pdf");
    }

    /** @return raw bytes served inline, without a download header */
    @GET
    @Path("/inline")
    public RawBody inline() {
        return new RawBody(DownloadFixtures.RAW, "text/plain; charset=UTF-8");
    }

    /** @return an ignored value, because the response body is set explicitly */
    @GET
    @Path("/explicit")
    public String explicit(Response response) {
        response.header("Content-Type", "application/x-custom");
        response.body(RawBody.download(DownloadFixtures.RAW, "export.bin"));
        return "ignored";
    }

    /** @return a JSON body whose content type is overridden by the caller */
    @GET
    @Path("/custom-type")
    public Map<String, Object> customType(Response response) {
        response.header("Content-Type", "application/x-custom");
        return Collections.singletonMap("ok", true);
    }

    /** @return a large file streamed from disk with a known content length */
    @GET
    @Path("/stream")
    public StreamBody stream() {
        return StreamBody.of(DownloadFixtures.FILE, "大文件.bin");
    }

    /** @return a streamed download whose length is unknown, forcing chunked encoding */
    @GET
    @Path("/chunked")
    public StreamBody chunked() {
        return StreamBody.of(new ByteArrayInputStream(DownloadFixtures.PAYLOAD),
                "application/octet-stream", "chunk.bin");
    }
}
