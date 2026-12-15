package com.example.tasktracker;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import static com.example.tasktracker.Dtos.*;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final AuthService auth;
    public AuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/auth/register") @ResponseStatus(HttpStatus.CREATED)
    public UserView register(@Valid @RequestBody Register request) { return auth.register(request); }

    @PostMapping("/auth/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody Login request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(auth.login(request));
    }

    @PostMapping("/auth/logout") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request) { auth.logout(SecurityConfig.bearer(request)); }

    @GetMapping("/users/me")
    public UserView profile(@AuthenticationPrincipal Long user) { return auth.profile(user); }

    @PutMapping("/users/me")
    public UserView update(@AuthenticationPrincipal Long user, @Valid @RequestBody ProfileUpdate request) { return auth.update(user, request); }
}
