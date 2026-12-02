package pe.agromarketperu.security;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class UserDetailsServiceImpl implements UserDetailsService {
    private final JdbcTemplate db;

    public UserDetailsServiceImpl(JdbcTemplate db) {
        this.db = db;
    }

    @Override
    public UserDetails loadUserByUsername(String correo) throws UsernameNotFoundException {
        List<AuthUser> users = db.query("SELECT id,nombre,correo,password_hash,rol FROM usuarios WHERE correo=?",
                (rs, n) -> new AuthUser(rs.getInt("id"), rs.getString("nombre"), rs.getString("correo"),
                        rs.getString("password_hash"), rs.getString("rol")),
                correo);
        if (users.isEmpty()) throw new UsernameNotFoundException("Usuario no encontrado");
        return users.get(0);
    }
}
