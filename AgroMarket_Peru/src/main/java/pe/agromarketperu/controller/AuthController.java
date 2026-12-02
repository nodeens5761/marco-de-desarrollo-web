package pe.agromarketperu.controller;

import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.agromarketperu.dto.AuthRequests;
import pe.agromarketperu.service.AuthService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/register")
    public Map<String, Object> register(@Valid @RequestBody AuthRequests.Register b) {
        auth.register(b.nombre(), b.correo(), b.password());
        return Map.of("ok", true);
    }

    @PostMapping("/login")
    public Map<String, Object> login(@Valid @RequestBody AuthRequests.Login b) {
        return auth.login(b.correo(), b.password());
    }

    @PostMapping("/admin")
    public Map<String, Object> admin(@Valid @RequestBody AuthRequests.Admin b) {
        return auth.admin(b.usuario(), b.password());
    }

    @PostMapping("/logout")
    public Map<String, Object> logout() {
        return Map.of("ok", true);
    }
}
