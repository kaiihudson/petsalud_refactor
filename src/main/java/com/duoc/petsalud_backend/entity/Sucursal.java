package com.duoc.petsalud_backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Sucursal {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;
    private String direccion;

    @OneToMany(mappedBy = "sucursal")
    private List<Gerente> gerentes;

    @OneToMany(mappedBy = "sucursal")
    private List<Producto> productos;
}
