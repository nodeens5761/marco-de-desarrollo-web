package pe.agromarketperu.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthRequests {
    private AuthRequests() {}

    public record Register(
            @NotBlank(message = "Ingresa tu nombre") @Size(max = 120, message = "El nombre es demasiado largo") String nombre,
            @NotBlank(message = "Ingresa tu correo") @Email(message = "Ingresa un correo válido") @Size(max = 160, message = "El correo es demasiado largo") String correo,
            @NotBlank(message = "Ingresa una contraseña") @Size(min = 6, max = 100, message = "La contraseña debe tener entre 6 y 100 caracteres") String password) {}

    public record Login(
            @NotBlank(message = "Ingresa tu correo") String correo,
            @NotBlank(message = "Ingresa tu contraseña") String password) {}

    public record Admin(
            @NotBlank(message = "Ingresa el usuario") String usuario,
            @NotBlank(message = "Ingresa la contraseña") String password) {}
}
