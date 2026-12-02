package pe.agromarketperu.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.agromarketperu.model.Product;

public interface ProductRepository extends JpaRepository<Product, Integer> {
    List<Product> findAllByOrderByNombreAscTiendaAsc();
    List<Product> findByClaveComparable(String claveComparable);
    List<Product> findByClaveComparableAndTiendaIgnoreCaseAndUnidadPrecioIgnoreCase(
            String claveComparable, String tienda, String unidadPrecio);
    List<Product> findByNombreIgnoreCaseAndTiendaIgnoreCaseAndUnidadPrecioIgnoreCase(
            String nombre, String tienda, String unidadPrecio);
    Optional<Product> findFirstByNombreIgnoreCaseAndTiendaIgnoreCase(String nombre, String tienda);
}
