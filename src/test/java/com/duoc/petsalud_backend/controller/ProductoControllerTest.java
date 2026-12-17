package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.ProductoRequest;
import com.duoc.petsalud_backend.dto.request.ProductoStockRequest;
import com.duoc.petsalud_backend.entity.CategoriaProducto;
import com.duoc.petsalud_backend.entity.Producto;
import com.duoc.petsalud_backend.entity.Proveedor;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Sucursal;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.*;
import com.duoc.petsalud_backend.service.ProductoService;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductoController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({RolHierarchy.class, SecurityConfig.class})
class ProductoControllerTest {

    @Autowired
    MockMvc mockMvc;

    private final JsonMapper objectMapper = JsonMapper.builder().build();

    @MockitoBean
    ProductoService productoService;

    @MockitoBean
    JwtUtils jwtUtils;

    @MockitoBean
    UsuarioDetailService userDetailsService;

    private Usuario usuario(Rol rol, long id) {
        return Usuario.builder()
                .id(id).email(rol.name().toLowerCase() + id + "@test.cl").password("hash")
                .nombre("Nombre").apellido("Apellido").rol(rol).activo(true)
                .build();
    }

    private Producto producto(long id) {
        return Producto.builder()
                .id(id).nombre("Juguete").stock(5).precio(new BigDecimal("1000"))
                .categoria(CategoriaProducto.ACCESORIO)
                .proveedor(Proveedor.builder().id(1).build())
                .sucursal(Sucursal.builder().id(2).build())
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build();
    }

    private RequestPostProcessor asUser(Rol rol, long id) {
        Usuario u = usuario(rol, id);
        Authentication auth = new UsernamePasswordAuthenticationToken(
                new UsuarioDetails(u), null,
                List.of(new SimpleGrantedAuthority("ROLE_" + rol.name())));
        return request -> {
            SecurityContextHolder.getContext().setAuthentication(auth);
            return request;
        };
    }

    @Test
    void findAll_staff_retornaProductos() throws Exception {
        when(productoService.findAll()).thenReturn(List.of(producto(1)));

        mockMvc.perform(get("/api/productos").with(asUser(Rol.RECEPCIONISTA, 30)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.productos.length()").value(1));
    }

    @Test
    void findAll_cliente_retorna403() throws Exception {
        mockMvc.perform(get("/api/productos").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_inventario_retorna201() throws Exception {
        when(productoService.save(any(Producto.class))).thenAnswer(inv -> {
            Producto p = inv.getArgument(0);
            p.setId(7);
            p.setProveedor(Proveedor.builder().id(1).build());
            p.setSucursal(Sucursal.builder().id(2).build());
            return p;
        });

        ProductoRequest request = new ProductoRequest("Pelota", 10, 2, new BigDecimal("500"),
                " description", CategoriaProducto.ACCESORIO, 1, 2);
        mockMvc.perform(post("/api/productos")
                        .with(asUser(Rol.INVENTARIO, 31))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Pelota"));
    }

    @Test
    void create_veterinario_retorna403() throws Exception {
        ProductoRequest request = new ProductoRequest("Pelota", 10, 2, new BigDecimal("500"),
                null, CategoriaProducto.ACCESORIO, 1, 2);
        mockMvc.perform(post("/api/productos")
                        .with(asUser(Rol.VETERINARIO, 32))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void ajustarStock_inventario_retorna200() throws Exception {
        when(productoService.ajustarStock(1, 7)).thenReturn(producto(1));

        mockMvc.perform(patch("/api/productos/1/stock")
                        .with(asUser(Rol.INVENTARIO, 31))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProductoStockRequest(7))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void ajustarStock_veterinario_retorna403() throws Exception {
        mockMvc.perform(patch("/api/productos/1/stock")
                        .with(asUser(Rol.VETERINARIO, 32))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProductoStockRequest(7))))
                .andExpect(status().isForbidden());
    }

    @Test
    void delete_gteSucursal_retorna403() throws Exception {
        mockMvc.perform(delete("/api/productos/1").with(asUser(Rol.GTE_SUCURSAL, 40)))
                .andExpect(status().isForbidden());
    }

    @Test
    void delete_gteGral_retorna204() throws Exception {
        mockMvc.perform(delete("/api/productos/1").with(asUser(Rol.GTE_GRAL, 41)))
                .andExpect(status().isNoContent());

        verify(productoService).deleteById(1);
    }
}
