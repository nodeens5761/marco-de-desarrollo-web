package pe.agromarketperu.security;

import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

public class AuthUser extends User {
    private final int id;
    private final String nombre;
    private final String rol;

    public AuthUser(int id, String nombre, String correo, String password, String rol) {
        super(correo, password, List.of(new SimpleGrantedAuthority("ROLE_" + rol.toUpperCase())));
        this.id = id;
        this.nombre = nombre;
        this.rol = rol;
    }

    public int getId() { return id; }
    public String getNombre() { return nombre; }
    public String getCorreo() { return getUsername(); }
    public String getRol() { return rol; }
}
