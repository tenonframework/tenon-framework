package com.example.mvc.controller;

import com.example.mvc.aop.Audit;
import com.example.mvc.model.User;
import com.example.mvc.service.AuditService;
import com.example.mvc.service.UserService;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.web.Context;
import org.tenonframework.web.Request;
import org.tenonframework.web.Response;
import org.tenonframework.web.adapt.RawBody;
import org.tenonframework.web.mark.Controller;

import com.google.inject.Inject;
import org.tenonframework.web.UploadedFile;
import org.tenonframework.web.mark.UploadFile;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;

import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;

/**
 * Example MVC controller exposing user operations over JAX-RS style routes.
 *
 * @author Tang
 */
@Controller
@Path("/users")
public class UserController {

    private static final Log LOG = LogFactory.getLog(UserController.class);
    private static final String UTF8_BOM = "\uFEFF";
    private static final String CSV_FILE_NAME = "用户列表.csv";
    private static final String CSV_CONTENT_TYPE = "text/csv; charset=UTF-8";

    @Inject
    private UserService userService;

    @Inject
    private AuditService auditService;


    /**
     * Returns all users.
     * @return the users
     */
    @GET
    public Object list() {
        return userService.findAll();
    }

    /**
     * Returns a single user by id.
     * @param id the id
     * @param ctx the web context
     * @param request the request
     * @param response the response
     * @return the user
     */
    @GET
    @Path("/{id}")
    public User get(@PathParam("id") long id, Context ctx, Request request, Response response) {
        Context ctx2 = Context.current(); // ctx == ctx2
        if (ctx != ctx2 || request != ctx.request() || response != ctx.response()) {
            throw new IllegalStateException("Context, Request and Response must be from the same exchange");
        }
        response.header("X-Tenon-Request-Id", request.pathParam("id"));
        LOG.info("Request " + request.method() + " " + request.path() + " id=" + id);
        return userService.find(id);
    }

    /**
     * Returns metadata using an explicit response body.
     * @param ctx the web context
     * @param request the request
     * @param response the response
     */
    @GET
    @Path("/meta")
    public void meta(Context ctx, Request request, Response response) {
        if (ctx != Context.current() || request != ctx.request() || response != ctx.response()) {
            throw new IllegalStateException("Context, Request and Response must be from the same exchange");
        }
        request.setAttribute("visited", Boolean.TRUE);
        response.status(201);
        response.header("X-Tenon-Path", request.path());
        response.body(java.util.Collections.singletonMap("method", request.method()));
    }

    /**
     * Returns the HTTP metadata exposed by the Request API.
     * @param request the request
     * @return the metadata
     */
    @GET
    @Path("/http")
    public Object http(Request request) {
        java.util.Map<String, Object> info = new java.util.LinkedHashMap<>();
        info.put("method", request.method());
        info.put("path", request.path());
        info.put("uri", request.uri());
        info.put("protocol", request.protocol());
        info.put("contentType", request.contentType());
        info.put("remoteAddress", request.remoteAddress());
        info.put("realIp", request.realIp());
        info.put("isGet", request.isGet());
        info.put("isPost", request.isPost());
        info.put("cookies", request.cookies());
        return info;
    }

    /**
     * Exports all users as a UTF-8 CSV download.
     *
     * <p>The file name is fixed on the server side, so no client input can reach the
     * {@code Content-Disposition} header. A UTF-8 BOM is prepended so spreadsheet applications
     * open the file with the correct encoding. For large exports return a
     * {@link org.tenonframework.web.adapt.StreamBody} instead of buffering the whole payload.</p>
     *
     * @return the CSV download body
     */
    @GET
    @Path("/download")
    public RawBody download() {
        List<User> users = userService.findAll();
        users.sort(Comparator.comparingLong(User::getId));
        StringBuilder csv = new StringBuilder(UTF8_BOM).append("id,name,email\n");
        for (User user : users) {
            csv.append(user.getId()).append(',')
                    .append(csvCell(user.getName())).append(',')
                    .append(csvCell(user.getEmail())).append('\n');
        }
        return RawBody.download(csv.toString().getBytes(StandardCharsets.UTF_8),
                CSV_CONTENT_TYPE, CSV_FILE_NAME);
    }

    /**
     * Quotes a CSV cell and neutralizes spreadsheet formula injection.
     * @param value the raw value
     * @return the quoted cell
     */
    private static String csvCell(String value) {
        String text = value == null ? "" : value;
        if (!text.isEmpty()) {
            char first = text.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@') {
                text = "'" + text;
            }
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }

    /**
     * Receives a single file through the {@code @UploadFile} parameter binding.
     * @param file the uploaded file
     * @param request the request
     * @return the upload metadata
     */
    @POST
    @Path("/upload")
    public Object upload(@UploadFile("file") UploadedFile file, Request request) {
        java.util.Map<String, Object> info = new java.util.LinkedHashMap<>();
        info.put("bound", file != null);
        info.put("formField", request.formField("note"));
        if (file != null) {
            info.put("name", file.name());
            info.put("originalName", file.originalName());
            info.put("contentType", file.contentType());
            info.put("size", file.size());
            try (java.io.InputStream in = file.inputStream()) {
                info.put("content", new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
            } catch (java.io.IOException e) {
                throw new IllegalStateException("Cannot read uploaded file", e);
            }
        }
        return info;
    }

    /**
     * Receives multiple files through the Request API accessors.
     * @param request the request
     * @return the upload metadata
     */
    @POST
    @Path("/uploads")
    public Object uploads(Request request) {
        java.util.Map<String, Object> info = new java.util.LinkedHashMap<>();
        info.put("multipart", request.isMultipart());
        info.put("fields", request.formFields());
        java.util.List<java.util.Map<String, Object>> files = new java.util.ArrayList<>();
        for (UploadedFile file : request.files("documents")) {
            java.util.Map<String, Object> one = new java.util.LinkedHashMap<>();
            one.put("originalName", file.originalName());
            one.put("size", file.size());
            files.add(one);
        }
        info.put("count", files.size());
        info.put("files", files);
        return info;
    }

    /**
     * Secure endpoint used to demonstrate interceptor matching and short-circuiting.
     * @param context the web context
     * @return the secure payload
     */
    @GET
    @Path("/secure")
    public Object secure(Context context) {
        java.util.Map<String, Object> info = new java.util.LinkedHashMap<>();
        info.put("secure", true);
        info.put("auth", context.request().header("X-Auth-Token"));
        return info;
    }

    /**
     * Reads the request body through the Request stream accessor.
     * @param request the request
     * @return the stream reading result
     * @throws java.io.IOException when the body cannot be read
     */
    @POST
    @Path("/stream")
    public Object stream(Request request) throws java.io.IOException {
        byte[] first;
        try (java.io.InputStream in = request.stream()) {
            first = in.readAllBytes();
        }
        byte[] second;
        try (java.io.InputStream in = request.stream()) {
            second = in.readAllBytes();
        }
        java.util.Map<String, Object> info = new java.util.LinkedHashMap<>();
        info.put("length", first.length);
        info.put("content", new String(first, java.nio.charset.StandardCharsets.UTF_8));
        info.put("repeatable", java.util.Arrays.equals(first, second));
        return info;
    }

    /**
     * Demonstrates a custom annotation on a controller method and on a service class.
     * @return the audited payload
     */
    @GET
    @Path("/audited")
    @Audit("method-level")
    public Object audited() {
        java.util.Map<String, Object> info = new java.util.LinkedHashMap<>();
        info.put("service", auditService.describe());
        return info;
    }

    /**
     * Saves a user from the JSON request body.
     * @param user the user
     * @return the saved user
     */
    @POST
    public User save(User user) {
        return userService.save(user);
    }

    /**
     * Simulates a slow downstream call for overload and back-pressure benchmarks.
     * @param ms requested delay in milliseconds, capped at 5000
     * @return a marker containing the actual delay
     * @throws InterruptedException if interrupted while waiting
     */
    @GET
    @Path("/slow")
    public Object slow(@QueryParam("ms") Integer ms) throws InterruptedException {
        int delay = ms == null ? 0 : Math.min(5000, Math.max(0, ms));
        Thread.sleep(delay);
        return java.util.Collections.singletonMap("sleptMs", delay);
    }
}
