package com.example.bench.springboot4.web;

import com.example.bench.springboot4.model.User;
import com.example.bench.springboot4.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Route-equivalent counterpart of Tenon's example-mvc UserController.
 *
 * @author Tang
 */
@RestController
@RequestMapping("/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public List<User> list() {
        return userService.findAll();
    }

    @GetMapping("/{id}")
    public User get(@PathVariable("id") long id, HttpServletResponse response) {
        response.setHeader("X-Tenon-Request-Id", String.valueOf(id));
        return userService.find(id);
    }

    @GetMapping("/meta")
    public ResponseEntity<Map<String, Object>> meta(HttpServletRequest request,
                                                    HttpServletResponse response) {
        response.setHeader("X-Tenon-Path", request.getRequestURI());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Collections.singletonMap("method", request.getMethod()));
    }

    @GetMapping("/secure")
    public Map<String, Object> secure(HttpServletRequest request) {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("secure", true);
        info.put("auth", request.getHeader("X-Auth-Token"));
        return info;
    }

    @PostMapping
    public User save(@RequestBody User user) {
        return userService.save(user);
    }

    @GetMapping("/slow")
    public Map<String, Object> slow(@RequestParam(name = "ms", required = false) Integer ms)
            throws InterruptedException {
        int delay = ms == null ? 0 : Math.min(5000, Math.max(0, ms));
        Thread.sleep(delay);
        return Collections.singletonMap("sleptMs", delay);
    }
}
