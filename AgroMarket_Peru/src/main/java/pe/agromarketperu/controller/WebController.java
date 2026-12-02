package pe.agromarketperu.controller;

import java.util.Comparator;
import java.util.stream.Collectors;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import pe.agromarketperu.dto.ProductGroup;
import pe.agromarketperu.model.Product;
import pe.agromarketperu.service.ProductService;

@Controller
public class WebController {
    private final ProductService products;

    public WebController(ProductService products) {
        this.products = products;
    }

    @GetMapping({"/", "/index.html"})
    public String home(Model model) {
        model.addAttribute("destacados", products.groups().stream().filter(g -> g.getOfertas().size() > 1).sorted(Comparator.comparing(ProductGroup::getAhorro).reversed()).limit(8).toList());
        return "index";
    }

    @GetMapping("/modulo-2-catalogo/index.html")
    public String catalog(Model model) {
        model.addAttribute("grupos", products.groups());
        model.addAttribute("productos", products.all());
        return "modulo-2-catalogo/index";
    }

    @GetMapping("/modulo-3-carrito-compras-historial/historial-precios.html")
    public String history(@RequestParam int id, Model model) {
        Product p = products.one(id);
        model.addAttribute("producto", p);
        if (p != null) {
            var rows = products.history(id);
            model.addAttribute("historial", rows);
            model.addAttribute("labels", rows.stream().map(x -> x.registradoEn().toLocalDate().toString()).collect(Collectors.toList()));
            model.addAttribute("values", rows.stream().map(x -> x.precio()).collect(Collectors.toList()));
        }
        return "modulo-3-carrito-compras-historial/historial-precios";
    }
}
